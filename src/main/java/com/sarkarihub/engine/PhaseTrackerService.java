package com.sarkarihub.engine;

import com.sarkarihub.config.AppProperties;
import com.sarkarihub.domain.*;
import com.sarkarihub.repo.PhaseRepository;
import com.sarkarihub.service.AlertService;
import com.sarkarihub.service.TaskService;
import com.sarkarihub.service.Texts;
import com.sarkarihub.service.TrackingService;
import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Module B: for every watched phase (see TrackingService) it reads the phase source, the recruitment sources and the
 * organization notice pages, and looks for the release (admit card, result...). It never changes a phase itself.
 * Found: an alert for a person to confirm. Not found: a record, and a manual task once the expected date has passed.
 */
@Service
public class PhaseTrackerService {
    public record Result(int found, int created, String message) {}

    private static final Set<String> STOP = Set.of("recruitment", "exam", "examination", "notice", "notification", "online", "form", "apply",
        "for", "the", "and", "of", "posts", "post", "result", "admit", "card", "2024", "2025", "2026", "2027", "2028", "advt", "advertisement");

    private final AppProperties props;
    private final TrackingService tracking;
    private final PhaseRepository phases;
    private final AdapterRegistry adapters;
    private final PageFetcher fetcher;
    private final PdfTextExtractor pdf;
    private final DedupService dedup;
    private final AlertService alerts;
    private final TaskService tasks;
    private final ScanLogger logger;

    public PhaseTrackerService(AppProperties props, TrackingService tracking, PhaseRepository phases, AdapterRegistry adapters,
                               PageFetcher fetcher, PdfTextExtractor pdf, DedupService dedup, AlertService alerts, TaskService tasks, ScanLogger logger) {
        this.props = props; this.tracking = tracking; this.phases = phases; this.adapters = adapters; this.fetcher = fetcher;
        this.pdf = pdf; this.dedup = dedup; this.alerts = alerts; this.tasks = tasks; this.logger = logger;
    }

    /** Checks the watched phases that are due. High priority or near dates are checked more often. */
    @Transactional
    public String runDue(boolean force) {
        int checked = 0, created = 0;
        for (TrackingService.WatchItem w : tracking.watchList()) {
            if (w.manual() || (!force && !isDue(w))) continue;
            Result r = check(w.p());
            checked++; created += r.created();
        }
        tasks.sync();
        return checked + " phases checked, " + created + " new alerts";
    }

    private boolean isDue(TrackingService.WatchItem w) {
        Phase p = w.p();
        if (p.getLastCheckAt() == null) return true;
        boolean hot = w.level() == Enums.Priority.CRITICAL || w.level() == Enums.Priority.HIGH
            || (p.getExpectedDate() != null && ChronoUnit.DAYS.between(LocalDate.now(), p.getExpectedDate()) <= 7);
        long hours = Duration.between(p.getLastCheckAt(), Instant.now()).toHours();
        return hours >= (hot ? props.getEngine().getHotIntervalHours() : props.getEngine().getColdIntervalHours());
    }

    @Transactional
    public Result check(Phase p) {
        Recruitment r = p.getRecruitment();
        Organization o = r.getOrganization();
        LinkedHashSet<String> urls = new LinkedHashSet<>();
        if (p.getSourceUrl() != null && !p.getSourceUrl().isBlank()) urls.add(p.getSourceUrl());
        for (RecruitmentSource rs : r.getSources()) urls.add(rs.getUrl());
        for (OrganizationSource os : o.getSources())
            if (os.isEnabled() && os.getType() != Enums.SourceType.RECRUITMENT && os.getType() != Enums.SourceType.OTHER) urls.add(os.getUrl());
        String subject = r.getTitle() + " / " + p.getName();
        if (urls.isEmpty()) {
            p.setLastCheckAt(Instant.now());
            p.setLastCheckResult("NO SOURCE: add a source URL or track manually");
            phases.save(p);
            tasks.ensureManual(p, "No source is saved for this phase. Add a source or check by hand.");
            logger.log("TRACK", o.getId(), r.getId(), p.getId(), subject, false, 0, 0, "No source URL");
            return new Result(0, 0, "No source");
        }
        List<String> kws = keywords(p);
        String qual = qualifier(p);
        int found = 0, created = 0, errors = 0, pdfs = 0;
        String lastError = "", evidence = "";
        Enums.Priority level = tracking.watchList().stream().filter(w -> w.p().getId().equals(p.getId())).map(TrackingService.WatchItem::level)
            .findFirst().orElse(Enums.Priority.MEDIUM);
        SourceAdapter ad = adapters.get("GENERIC_HTML");
        for (String url : urls) {
            try {
                for (FoundItem it : ad.fetch(url, "a[href]")) {
                    String t = Texts.norm(it.title());
                    if (!containsAny(t, kws) || (qual != null && !t.contains(qual))) continue;
                    boolean ok = matches(r, it.title());
                    if (!ok && it.pdf() && props.getEngine().isPdfDeepScan() && pdfs < props.getEngine().getMaxPdfPerRun()) {
                        try {
                            pdfs++;
                            ok = matches(r, it.title() + " " + pdf.firstPages(fetcher.bytes(it.url()), props.getEngine().getPdfMaxPages()));
                        } catch (IOException ignored) { /* skip this PDF */ }
                    }
                    if (!ok) continue;
                    found++;
                    String fp = Texts.sha256("phase|" + p.getId() + "|" + DedupService.normUrl(it.url()));
                    if (dedup.seenFp(fp)) continue;
                    evidence = "Matched \"" + it.title() + "\" on " + url;
                    alerts.raise(Enums.AlertKind.PHASE_FOUND, o, r, p, r.getTitle() + ": " + p.getName() + " found", r.getAdvertisementNo(),
                        it.url(), evidence, 80, level, fp);
                    dedup.save(fp, it.title(), o.getId(), "ALERTED: phase " + p.getName(), null);
                    created++;
                }
            } catch (IOException e) { errors++; lastError = String.valueOf(e.getMessage()); }
        }
        boolean allFailed = errors == urls.size();
        String msg = created > 0 ? "FOUND: " + evidence : found > 0 ? "FOUND earlier (already reported)"
            : allFailed ? "SOURCE ERROR: " + lastError : "NOT_FOUND on " + urls.size() + " sources";
        p.setLastCheckAt(Instant.now());
        p.setLastCheckResult(Texts.cut(msg, 300));
        phases.save(p);
        logger.log("TRACK", o.getId(), r.getId(), p.getId(), subject, !allFailed, found, created, msg);
        boolean overdue = p.getExpectedDate() != null && p.getExpectedDate().isBefore(LocalDate.now());
        if (created == 0 && found == 0 && (overdue || allFailed))
            tasks.ensureManual(p, "The engine could not find this online (" + msg + "). Check the official source yourself.");
        return new Result(found, created, msg);
    }

    static List<String> keywords(Phase p) {
        String n = p.getName().toLowerCase();
        if (n.contains("admit") || n.contains("hall ticket")) return List.of("admit card", "hall ticket", "call letter", "e admit");
        if (n.contains("final")) return List.of("final result", "final merit", "final selection", "final list");
        if (n.contains("result") || n.contains("merit")) return List.of("result", "merit list", "scorecard", "declared");
        if (n.contains("answer")) return List.of("answer key");
        if (n.contains("exam")) return List.of("exam date", "exam schedule", "examination schedule", "time table", "timetable");
        if (n.contains("physical") || n.contains("pet") || n.contains("pst")) return List.of("physical", "pet", "pst", "measurement");
        return List.of(Texts.norm(n));
    }

    static String qualifier(Phase p) {
        String n = p.getName().toLowerCase();
        return n.contains("pre") ? "pre" : n.contains("main") ? "main" : null;
    }

    private static boolean containsAny(String text, List<String> kws) {
        for (String k : kws) if (text.contains(Texts.norm(k))) return true;
        return false;
    }

    /** The text names this recruitment: same advertisement number, or most of its distinctive title words. */
    static boolean matches(Recruitment r, String text) {
        String t = Texts.norm(text);
        String adv = r.getAdvertisementNo();
        if (adv != null && !adv.isBlank() && t.contains(Texts.norm(adv))) return true;
        Set<String> toks = new HashSet<>();
        for (String w : Texts.tokens(r.getTitle())) if (w.length() >= 3 && !STOP.contains(w)) toks.add(w);
        if (toks.isEmpty()) return false;
        long hit = toks.stream().filter(t::contains).count();
        return hit >= 2 && hit >= Math.ceil(toks.size() * 0.6);
    }
}
