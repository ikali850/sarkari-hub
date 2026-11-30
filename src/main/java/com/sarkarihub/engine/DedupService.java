package com.sarkarihub.engine;

import com.sarkarihub.domain.Organization;
import com.sarkarihub.domain.Recruitment;
import com.sarkarihub.domain.SeenItem;
import com.sarkarihub.repo.RecruitmentRepository;
import com.sarkarihub.repo.SeenItemRepository;
import com.sarkarihub.service.Texts;
import java.net.URI;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Duplicate prevention. Every handled item is remembered by two fingerprints (its URL and its title),
 * so the same notice is never alerted twice, even if the page order or the title text changes slightly.
 */
@Service
public class DedupService {
    private final SeenItemRepository seen;
    private final RecruitmentRepository recs;

    public DedupService(SeenItemRepository seen, RecruitmentRepository recs) { this.seen = seen; this.recs = recs; }

    public static String normUrl(String u) {
        try {
            URI x = new URI(u);
            String p = x.getPath() == null ? "" : x.getPath().replaceAll("/+$", "");
            return (x.getHost() == null ? "" : x.getHost().toLowerCase()) + p + (x.getQuery() == null ? "" : "?" + x.getQuery());
        } catch (Exception e) { return u; }
    }

    public String urlFp(Long orgId, String url) { return Texts.sha256("u|" + orgId + "|" + normUrl(url)); }
    public String titleFp(Long orgId, String title) { return Texts.sha256("t|" + orgId + "|" + Texts.norm(title)); }

    public boolean isSeen(Long orgId, String title, String url) {
        return seen.existsByFingerprint(urlFp(orgId, url)) || seen.existsByFingerprint(titleFp(orgId, title));
    }

    public boolean seenFp(String fp) { return seen.existsByFingerprint(fp); }

    @Transactional
    public void remember(Long orgId, String title, String url, String reason, String contentHash) {
        save(urlFp(orgId, url), title, orgId, reason, contentHash);
        save(titleFp(orgId, title), title, orgId, reason, null);
    }

    @Transactional
    public void save(String fp, String title, Long orgId, String reason, String contentHash) {
        SeenItem s = seen.findByFingerprint(fp).orElseGet(SeenItem::new);
        s.setFingerprint(fp);
        s.setTitle(Texts.cut(title, 300));
        s.setOrganizationId(orgId);
        s.setReason(Texts.cut(reason, 200));
        if (contentHash != null) s.setContentHash(contentHash);
        seen.save(s);
    }

    /** Finds an existing recruitment of the same organization by advertisement number, or by a very similar title. */
    public Optional<Recruitment> match(Organization o, String title, String adv) {
        if (adv != null && !adv.isBlank()) {
            Optional<Recruitment> a = recs.findFirstByOrganizationIdAndAdvertisementNoIgnoreCase(o.getId(), adv);
            if (a.isPresent()) return a;
        }
        for (Recruitment r : recs.findByOrganizationId(o.getId()))
            if (Texts.similarity(r.getTitle(), title) >= 0.8) return Optional.of(r);
        return Optional.empty();
    }
}
