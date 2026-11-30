package com.sarkarihub.engine;

import com.sarkarihub.config.AppProperties;
import com.sarkarihub.domain.*;
import com.sarkarihub.repo.*;
import com.sarkarihub.service.AlertService;
import com.sarkarihub.service.Texts;
import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Module A: reads the URLs of each organization (as set in its scan frequency) and raises alerts for new notices.
 * Handled items are remembered, so nothing is alerted twice.
 */
@Service
public class OrganizationScanService {

    public record Summary(int sources, int items, int created, int skipped, int failed) {
        public String text() { return sources + " sources, " + items + " links read, " + created + " new alerts, " + skipped + " skipped, " + failed + " failed"; }
    }

    private static final class Run { int items, created, skipped, failed, pdfCount; }

    private final AppProperties props;
    private final OrganizationRepository orgs;
    private final OrganizationSourceRepository sources;
    private final SeenItemRepository seenRepo;
    private final AdapterRegistry adapters;
    private final PageFetcher fetcher;
    private final PdfTextExtractor pdf;
    private final NoticeClassifier classifier;
    private final DedupService dedup;
    private final AlertService alerts;
    private final ScanLogger logger;
    private final AtomicBoolean running = new AtomicBoolean(false);

    public OrganizationScanService(AppProperties props, OrganizationRepository orgs, OrganizationSourceRepository sources,
                                   SeenItemRepository seenRepo, AdapterRegistry adapters, PageFetcher fetcher, PdfTextExtractor pdf,
                                   NoticeClassifier classifier, DedupService dedup, AlertService alerts, ScanLogger logger) {
        this.props = props; this.orgs = orgs; this.sources = sources; this.seenRepo = seenRepo; this.adapters = adapters;
        this.fetcher = fetcher; this.pdf = pdf; this.classifier = classifier; this.dedup = dedup; this.alerts = alerts; this.logger = logger;
    }

    public static boolean due(Organization o) {
        if (!o.isMonitoringEnabled()) return false;
        if (o.getLastScanAt() == null) return true;
        long hours = Duration.between(o.getLastScanAt(), Instant.now()).toHours();
        return o.getScanFrequency() == Enums.ScanFrequency.WEEKLY ? hours >= 167 : hours >= 23;
    }

    /** Scans every organization that is due (or all enabled ones when force is true). */
    public String runDue(boolean force) {
        if (!running.compareAndSet(false, true)) return "A scan is already running";
        try {
            int n = 0, created = 0;
            for (Organization o : orgs.findByMonitoringEnabledTrue()) {
                if (!force && !due(o)) continue;
                Summary s = scan(o.getId(), force);
                n++; created += s.created();
            }
            return n + " organizations scanned, " + created + " new alerts";
        } finally { running.set(false); }
    }

    @Transactional
    public Summary scan(Long orgId, boolean force) {
        Organization o = orgs.findById(orgId).orElseThrow();
        Run run = new Run();
        int count = 0;
        for (OrganizationSource s : o.getSources()) {
            if (!s.isEnabled()) continue;
            count++;
            scanSource(o, s, force, run);
        }
        o.setLastScanAt(Instant.now());
        orgs.save(o);
        return new Summary(count, run.items, run.created, run.skipped, run.failed);
    }

    private void scanSource(Organization o, OrganizationSource s, boolean force, Run run) {
        try {
            SourceAdapter ad = adapters.get(s.getAdapterType());
            List<FoundItem> items = ad.fetch(s.getUrl(), s.getItemSelector());
            if (items.isEmpty()) throw new IOException("0 links found. The page layout or the selector may have changed.");
            run.items += items.size();
            String hash = Texts.sha256(items.stream().map(i -> i.title() + "|" + i.url()).sorted().collect(Collectors.joining("\n")));
            s.setLastScanAt(Instant.now()); s.setLastStatus("OK"); s.setFailCount(0); s.setLastError(null);
            if (!force && hash.equals(s.getLastHash())) {
                sources.save(s);
                logger.log("DISCOVER", o.getId(), null, null, o.getShortName() + " / " + s.getLabel(), true, items.size(), 0, "No change since the last scan");
                return;
            }
            int before = run.created;
            for (FoundItem it : items) process(o, s, it, run);
            s.setLastHash(hash);
            sources.save(s);
            logger.log("DISCOVER", o.getId(), null, null, o.getShortName() + " / " + s.getLabel(), true, items.size(), run.created - before,
                "Read " + items.size() + " links, " + (run.created - before) + " new alerts");
        } catch (Exception e) {
            run.failed++;
            s.setFailCount(s.getFailCount() + 1); s.setLastStatus("FAILED"); s.setLastScanAt(Instant.now());
            s.setLastError(Texts.cut(String.valueOf(e.getMessage()), 400));
            sources.save(s);
            logger.log("DISCOVER", o.getId(), null, null, o.getShortName() + " / " + s.getLabel(), false, 0, 0, "FAILED: " + e.getMessage());
            alerts.raise(Enums.AlertKind.SOURCE_FAILED, o, null, null, "Source failed: " + o.getShortName() + " / " + s.getLabel(), null,
                s.getUrl(), e.getMessage(), 0, Enums.Priority.MEDIUM, "fail|" + s.getId());
        }
    }

    private void process(Organization o, OrganizationSource s, FoundItem it, Run run) {
        Long oid = o.getId();
        AppProperties.Engine e = props.getEngine();
        if (dedup.isSeen(oid, it.title(), it.url())) {
            if (it.pdf() && e.isPdfDeepScan()) checkRevision(o, it, run);
            run.skipped++;
            return;
        }
        String pdfText = "", hash = null;
        NoticeClassifier.Result pre = classifier.classify(it.title(), "");
        if (it.pdf() && e.isPdfDeepScan() && run.pdfCount < e.getMaxPdfPerRun() && (pre.recruitment() || pre.updateLike() || pre.confidence() > 0)) {
            try {
                byte[] b = fetcher.bytes(it.url());
                run.pdfCount++;
                hash = Texts.sha256(b);
                pdfText = pdf.firstPages(b, e.getPdfMaxPages());
            } catch (IOException ignored) { /* keep going without the PDF text */ }
        }
        NoticeClassifier.Result c = classifier.classify(it.title(), pdfText);
        String fp = dedup.urlFp(oid, it.url());
        String evidence = pdfText.isBlank() ? "Listed on " + s.getLabel() + (it.dateText().isBlank() ? "" : " (" + it.dateText() + ")") : Texts.cut(pdfText, 600);
        Optional<Recruitment> m = dedup.match(o, it.title(), c.advNo());
        if (m.isPresent()) {
            if (c.updateLike()) {
                alerts.raise(Enums.AlertKind.UPDATE, o, m.get(), null, it.title(), c.advNo(), it.url(), evidence, 75, Enums.Priority.CRITICAL, fp);
                dedup.remember(oid, it.title(), it.url(), "ALERTED: update for " + m.get().getTitle(), hash);
                run.created++;
            } else {
                dedup.remember(oid, it.title(), it.url(), "AUTO: already covered by " + m.get().getTitle(), hash);
                run.skipped++;
            }
            return;
        }
        if (!c.recruitment()) {
            dedup.remember(oid, it.title(), it.url(), "AUTO_NOISE: not a recruitment (confidence " + c.confidence() + ")", hash);
            run.skipped++;
            return;
        }
        alerts.raise(Enums.AlertKind.NEW_NOTICE, o, null, null, it.title(), c.advNo(), it.url(), evidence, c.confidence(),
            c.confidence() >= 60 ? Enums.Priority.HIGH : Enums.Priority.MEDIUM, fp);
        dedup.remember(oid, it.title(), it.url(), "ALERTED: new notice", hash);
        run.created++;
    }

    /** A PDF already known has changed: the organization published a revised document. */
    private void checkRevision(Organization o, FoundItem it, Run run) {
        if (run.pdfCount >= props.getEngine().getMaxPdfPerRun()) return;
        String ufp = dedup.urlFp(o.getId(), it.url());
        SeenItem s = seenRepo.findByFingerprint(ufp).orElse(null);
        if (s == null || s.getContentHash() == null) return;
        try {
            byte[] b = fetcher.bytes(it.url());
            run.pdfCount++;
            String h = Texts.sha256(b);
            if (!h.equals(s.getContentHash())) {
                s.setContentHash(h);
                seenRepo.save(s);
                alerts.raise(Enums.AlertKind.DOCUMENT_REVISED, o, null, null, "Document revised: " + it.title(), null, it.url(),
                    "The PDF content changed since the last scan. Compare dates and vacancies.", 70, Enums.Priority.HIGH, Texts.sha256("rev|" + ufp + "|" + h));
                run.created++;
            }
        } catch (IOException ignored) { /* try again next scan */ }
    }
}
