package com.sarkarihub.service;

import com.sarkarihub.config.NotFoundException;
import com.sarkarihub.domain.*;
import com.sarkarihub.repo.*;
import jakarta.persistence.criteria.Predicate;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RecruitmentService {

    public record ClosingItem(Recruitment r, Phase p, long days) {}

    private final RecruitmentRepository recs;
    private final OrganizationRepository orgs;
    private final AppUserRepository users;
    private final TaskRepository tasks;
    private final AlertRepository alerts;
    private final ScanLogRepository logs;
    private final CommentRepository comments;
    private final PhaseDateChangeRepository changes;
    private final HtmlSanitizer html;

    public RecruitmentService(RecruitmentRepository recs, OrganizationRepository orgs, AppUserRepository users, TaskRepository tasks,
                              AlertRepository alerts, ScanLogRepository logs, CommentRepository comments,
                              PhaseDateChangeRepository changes, HtmlSanitizer html) {
        this.recs = recs; this.orgs = orgs; this.users = users; this.tasks = tasks; this.alerts = alerts;
        this.logs = logs; this.comments = comments; this.changes = changes; this.html = html;
    }

    // ---------- lookup ----------
    public Recruitment get(Long id) { return recs.findById(id).orElseThrow(() -> new NotFoundException("Recruitment not found")); }

    public Page<Recruitment> search(String q, Long orgId, Enums.RecruitmentStatus st, int page, int size) {
        Specification<Recruitment> spec = (root, cq, cb) -> {
            List<Predicate> p = new ArrayList<>();
            if (q != null && !q.isBlank()) {
                String l = "%" + q.toLowerCase() + "%";
                p.add(cb.or(cb.like(cb.lower(root.get("title")), l), cb.like(cb.lower(root.get("advertisementNo")), l)));
            }
            if (orgId != null) p.add(cb.equal(root.get("organization").get("id"), orgId));
            if (st != null) p.add(cb.equal(root.get("status"), st));
            return cb.and(p.toArray(new Predicate[0]));
        };
        return recs.findAll(spec, PageRequest.of(Math.max(page, 0), size, Sort.by(Sort.Direction.DESC, "updatedAt")));
    }

    /** Duplicate guard: same organization and advertisement number, or same organization, year and a very similar title. */
    public Optional<Recruitment> findDuplicate(Long orgId, String title, String adv, int year, Long excludeId) {
        if (orgId == null) return Optional.empty();
        if (adv != null && !adv.isBlank()) {
            Optional<Recruitment> a = recs.findFirstByOrganizationIdAndAdvertisementNoIgnoreCase(orgId, adv.trim());
            if (a.isPresent() && !a.get().getId().equals(excludeId)) return a;
        }
        for (Recruitment r : recs.findByOrganizationId(orgId)) {
            if (r.getId().equals(excludeId) || r.getYear() != year) continue;
            if (Texts.similarity(r.getTitle(), title) >= 0.8) return Optional.of(r);
        }
        return Optional.empty();
    }

    // ---------- create and update ----------
    @Transactional
    public Recruitment create(Recruitment f, Long orgId, Long editorId, String template) {
        Organization o = orgs.findById(orgId).orElseThrow(() -> new NotFoundException("Organization not found"));
        Recruitment r = new Recruitment();
        copy(f, r);
        r.setOrganization(o);
        r.setSlug(Texts.uniqueSlug(f.getTitle() + "-" + f.getYear(), recs::existsBySlug));
        r.setAssignedEditor(editorId == null ? null : users.findById(editorId).orElse(null));
        recs.save(r);
        if (template != null && !template.isBlank() && !"none".equals(template)) applyTemplate(r, template, "");
        return r;
    }

    @Transactional
    public void update(Recruitment r, Recruitment f, Long orgId, Long editorId) {
        copy(f, r);
        if (orgId != null) orgs.findById(orgId).ifPresent(r::setOrganization);
        r.setAssignedEditor(editorId == null ? null : users.findById(editorId).orElse(null));
        r.setUpdatedAt(Instant.now());
        recs.save(r);
    }

    private void copy(Recruitment f, Recruitment r) {
        r.setTitle(f.getTitle().trim());
        r.setAdvertisementNo(f.getAdvertisementNo() == null || f.getAdvertisementNo().isBlank() ? null : f.getAdvertisementNo().trim());
        r.setYear(f.getYear());
        r.setVacancies(f.getVacancies());
        r.setSummary(f.getSummary() == null || f.getSummary().isBlank() ? null : f.getSummary().trim());
        r.setManualCategory(f.getManualCategory());
        r.setTrendingRank(f.getTrendingRank());
        r.setPriorityOverride(f.getPriorityOverride());
    }

    @Transactional
    public void delete(Long id) {
        Recruitment r = get(id);
        for (Phase p : r.getPhases()) changes.deleteByPhaseId(p.getId());
        tasks.deleteByRecruitmentId(id);
        alerts.deleteByRecruitmentId(id);
        logs.deleteByRecruitmentId(id);
        comments.deleteByRecruitmentId(id);
        recs.delete(r);
    }

    @Transactional
    public void publish(Recruitment r, boolean publish) {
        r.setPublished(publish);
        if (publish && r.getStatus() == Enums.RecruitmentStatus.DRAFT) r.setStatus(Enums.RecruitmentStatus.ACTIVE);
        r.setUpdatedAt(Instant.now());
        recs.save(r);
    }

    /** Final result is out: mark completed, and optionally archive it. Tracking and its tasks stop. */
    @Transactional
    public void complete(Recruitment r, boolean archive) {
        r.setStatus(archive ? Enums.RecruitmentStatus.ARCHIVED : Enums.RecruitmentStatus.COMPLETED);
        r.setCompletedAt(Instant.now());
        r.setUpdatedAt(Instant.now());
        recs.save(r);
    }

    @Transactional
    public void reopen(Recruitment r) {
        r.setStatus(Enums.RecruitmentStatus.ACTIVE);
        r.setCompletedAt(null);
        recs.save(r);
    }

    // ---------- phases ----------
    private static String[] a(String... x) { return x; }

    private static List<String[]> template(String t) {
        switch (t) {
            case "std": return List.of(a("Notification", "C", "0", "0"), a("Application", "P", "20", "0"), a("Admit Card", "N", "40", "1"),
                a("Exam", "N", "55", "0"), a("Result", "N", "85", "1"), a("Physical Test", "N", "110", "0"), a("Final Result", "N", "140", "1"));
            case "common": return List.of(a("Notification", "C", "0", "0"), a("Application", "P", "20", "0"));
            case "group": return List.of(a("Admit Card", "N", "40", "1"), a("Exam", "N", "55", "0"), a("Result", "N", "85", "1"),
                a("Physical Test", "N", "110", "0"), a("Final Result", "N", "140", "1"));
            case "premain": return List.of(a("Pre Admit Card", "N", "40", "1"), a("Pre Exam", "N", "55", "0"), a("Pre Result", "N", "80", "1"),
                a("Main Admit Card", "N", "100", "1"), a("Main Exam", "N", "115", "0"), a("Main Result", "N", "140", "1"), a("Final Result", "N", "160", "1"));
            default: return null;
        }
    }

    private String defaultSource(Recruitment r) {
        for (OrganizationSource s : r.getOrganization().getSources())
            if (s.isEnabled() && s.getType() == Enums.SourceType.NOTICE) return s.getUrl();
        return r.getSources().isEmpty() ? null : r.getSources().get(0).getUrl();
    }

    @Transactional
    public void applyTemplate(Recruitment r, String template, String group) {
        List<String[]> l = template(template);
        if (l == null) return;
        int order = r.getPhases().stream().mapToInt(Phase::getSortOrder).max().orElse(0) + 10;
        String src = defaultSource(r);
        LocalDate today = LocalDate.now();
        for (String[] x : l) {
            Phase p = new Phase();
            p.setRecruitment(r);
            p.setGroupName(group == null ? "" : group.trim());
            p.setName(x[0]);
            p.setSortOrder(order); order += 10;
            p.setStatus("C".equals(x[1]) ? Enums.PhaseStatus.COMPLETED : "P".equals(x[1]) ? Enums.PhaseStatus.IN_PROGRESS : Enums.PhaseStatus.NOT_STARTED);
            if ("C".equals(x[1])) p.setActualDate(today);
            if ("P".equals(x[1])) p.setStartDate(today);
            p.setExpectedDate(today.plusDays(Long.parseLong(x[2])));
            p.setAwaitedRelease("1".equals(x[3]));
            p.setSourceUrl(src);
            r.getPhases().add(p);
        }
        r.setUpdatedAt(Instant.now());
        recs.save(r);
    }

    @Transactional
    public void addPhase(Recruitment r, Phase f) {
        Phase p = new Phase();
        p.setRecruitment(r);
        copyPhase(f, p);
        if (f.getSortOrder() == 0) p.setSortOrder(r.getPhases().stream().mapToInt(Phase::getSortOrder).max().orElse(0) + 10);
        r.getPhases().add(p);
        r.setUpdatedAt(Instant.now());
        recs.save(r);
    }

    @Transactional
    public void updatePhase(Phase p, Phase f, String by) {
        LocalDate old = p.getExpectedDate();
        copyPhase(f, p);
        if (old != null && f.getExpectedDate() != null && !old.equals(f.getExpectedDate())) {
            PhaseDateChange c = new PhaseDateChange();
            c.setPhase(p); c.setOldDate(old); c.setNewDate(f.getExpectedDate()); c.setReason("Edited"); c.setChangedBy(by);
            changes.save(c);
        }
        p.getRecruitment().setUpdatedAt(Instant.now());
    }

    private void copyPhase(Phase f, Phase p) {
        p.setName(f.getName().trim());
        p.setGroupName(f.getGroupName() == null ? "" : f.getGroupName().trim());
        if (f.getSortOrder() != 0) p.setSortOrder(f.getSortOrder());
        p.setStatus(f.getStatus() == null ? Enums.PhaseStatus.NOT_STARTED : f.getStatus());
        p.setStartDate(f.getStartDate());
        p.setExpectedDate(f.getExpectedDate());
        p.setActualDate(f.getActualDate());
        p.setAwaitedRelease(f.isAwaitedRelease());
        p.setMode(f.getMode() == null ? Enums.TrackMode.AUTO : f.getMode());
        p.setSourceUrl(f.getSourceUrl() == null || f.getSourceUrl().isBlank() ? null : f.getSourceUrl().trim());
    }

    @Transactional
    public void deletePhase(Recruitment r, Long phaseId) {
        changes.deleteByPhaseId(phaseId);
        tasks.deleteByPhaseId(phaseId);
        alerts.deleteByPhaseId(phaseId);
        r.getPhases().removeIf(p -> p.getId().equals(phaseId));
        recs.save(r);
    }

    // ---------- sections and sources ----------
    @Transactional
    public void saveSection(Recruitment r, Long id, Section f) {
        Section s;
        if (id == null) {
            s = new Section();
            s.setRecruitment(r);
            s.setSortOrder(r.getSections().stream().mapToInt(Section::getSortOrder).max().orElse(0) + 10);
            r.getSections().add(s);
        } else {
            s = r.getSections().stream().filter(x -> x.getId().equals(id)).findFirst().orElseThrow(() -> new NotFoundException("Section"));
        }
        s.setHeading(f.getHeading().trim());
        s.setHeadingStyle(f.getHeadingStyle() == null ? "bar" : f.getHeadingStyle());
        s.setBodyHtml(html.clean(f.getBodyHtml()));
        s.setVisible(f.isVisible());
        if (f.getSortOrder() != 0) s.setSortOrder(f.getSortOrder());
        r.setUpdatedAt(Instant.now());
        recs.save(r);
    }

    @Transactional
    public void deleteSection(Recruitment r, Long id) { r.getSections().removeIf(s -> s.getId().equals(id)); recs.save(r); }

    @Transactional
    public void addSource(Recruitment r, RecruitmentSource f) {
        RecruitmentSource s = new RecruitmentSource();
        s.setRecruitment(r); s.setLabel(f.getLabel().trim()); s.setUrl(f.getUrl().trim());
        r.getSources().add(s);
        recs.save(r);
    }

    @Transactional
    public void deleteSource(Recruitment r, Long id) { r.getSources().removeIf(s -> s.getId().equals(id)); recs.save(r); }

    // ---------- public side ----------
    public Enums.PostCategory category(Recruitment r) {
        if (r.getManualCategory() != null) return r.getManualCategory();
        Phase last = null;
        for (Phase p : r.getPhases())
            if (p.getStatus() == Enums.PhaseStatus.COMPLETED && (last == null || p.getSortOrder() >= last.getSortOrder())) last = p;
        if (last == null) return Enums.PostCategory.LATEST_JOBS;
        String n = last.getName().toLowerCase();
        if (n.contains("result") || n.contains("merit") || n.contains("final")) return Enums.PostCategory.RESULT;
        if (n.contains("admit")) return Enums.PostCategory.ADMIT_CARD;
        if (n.contains("exam")) return Enums.PostCategory.EXAM;
        return Enums.PostCategory.LATEST_JOBS;
    }

    @Transactional(readOnly = true)
    public List<Recruitment> publicList() {
        List<Recruitment> l = recs.findByPublishedTrueAndStatusIn(List.of(Enums.RecruitmentStatus.ACTIVE, Enums.RecruitmentStatus.COMPLETED));
        l.sort((x, y) -> y.getUpdatedAt().compareTo(x.getUpdatedAt()));
        return l;
    }

    @Transactional(readOnly = true)
    public List<Recruitment> byCategory(Enums.PostCategory c) {
        return publicList().stream().filter(r -> category(r) == c).collect(Collectors.toList());
    }

    /** Pinned posts (trendingRank) first, then the rest by page views. */
    @Transactional(readOnly = true)
    public List<Recruitment> trending(int n) {
        List<Recruitment> all = publicList();
        List<Recruitment> pinned = all.stream().filter(r -> r.getTrendingRank() != null)
            .sorted(Comparator.comparingInt(Recruitment::getTrendingRank)).collect(Collectors.toList());
        List<Recruitment> rest = all.stream().filter(r -> r.getTrendingRank() == null)
            .sorted((x, y) -> Long.compare(y.getHits(), x.getHits())).collect(Collectors.toList());
        List<Recruitment> out = new ArrayList<>(pinned);
        out.addAll(rest);
        return out.size() > n ? out.subList(0, n) : out;
    }

    @Transactional(readOnly = true)
    public List<ClosingItem> closing(int withinDays) {
        LocalDate today = LocalDate.now();
        List<ClosingItem> out = new ArrayList<>();
        for (Recruitment r : recs.findByPublishedTrueAndStatusIn(List.of(Enums.RecruitmentStatus.ACTIVE)))
            for (Phase p : r.getPhases()) {
                if (p.isAwaitedRelease() || p.getStatus() != Enums.PhaseStatus.IN_PROGRESS || p.getExpectedDate() == null) continue;
                if (!p.getName().toLowerCase().contains("applic")) continue;
                long d = ChronoUnit.DAYS.between(today, p.getExpectedDate());
                if (d >= 0 && d <= withinDays) out.add(new ClosingItem(r, p, d));
            }
        out.sort(Comparator.comparingLong(ClosingItem::days));
        return out;
    }

    public void incrementHits(Long id) { recs.incrementHits(id); }
}
