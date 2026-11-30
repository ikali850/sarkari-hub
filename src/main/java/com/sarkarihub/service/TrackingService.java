package com.sarkarihub.service;

import com.sarkarihub.domain.*;
import com.sarkarihub.repo.*;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The tracking rule:
 *  - A date based phase (Application, Exam) is NOT monitored. It simply ends on its date.
 *  - When it ends, the next phase that waits for an official release (Admit Card, Result) becomes the watched phase.
 *  - Each post group (for example Constable and Sub Inspector) is tracked separately.
 */
@Service
public class TrackingService {

    public record WatchItem(Recruitment r, Phase p, String group, int score, Enums.Priority level, long overdueDays, boolean manual) {}
    public record PhaseView(Phase phase, Enums.PhaseState state) {}
    public record GroupView(String name, List<PhaseView> phases) {}

    private final RecruitmentRepository recs;
    private final PhaseRepository phases;
    private final PhaseDateChangeRepository changes;
    private final ScanLogRepository logs;
    private final PriorityService priority;

    public TrackingService(RecruitmentRepository recs, PhaseRepository phases, PhaseDateChangeRepository changes,
                           ScanLogRepository logs, PriorityService priority) {
        this.recs = recs; this.phases = phases; this.changes = changes; this.logs = logs; this.priority = priority;
    }

    public static boolean ended(Phase p, LocalDate today) {
        Enums.PhaseStatus s = p.getStatus();
        if (s == Enums.PhaseStatus.COMPLETED || s == Enums.PhaseStatus.CANCELLED || s == Enums.PhaseStatus.NOT_REQUIRED) return true;
        return !p.isAwaitedRelease() && p.getExpectedDate() != null && p.getExpectedDate().isBefore(today)
            && (s == Enums.PhaseStatus.IN_PROGRESS || s == Enums.PhaseStatus.NOT_STARTED);
    }

    public Map<String, List<Phase>> groups(Recruitment r) {
        List<Phase> all = new ArrayList<>(r.getPhases());
        all.sort(Comparator.comparingInt(Phase::getSortOrder).thenComparing(x -> x.getId() == null ? 0L : x.getId()));
        Set<String> names = new LinkedHashSet<>();
        for (Phase p : all) if (!blank(p.getGroupName())) names.add(p.getGroupName());
        Map<String, List<Phase>> m = new LinkedHashMap<>();
        if (names.isEmpty()) { m.put("", all); return m; }
        for (String n : names) {
            List<Phase> l = new ArrayList<>();
            for (Phase p : all) if (blank(p.getGroupName()) || p.getGroupName().equals(n)) l.add(p);
            m.put(n, l);
        }
        return m;
    }

    private static boolean blank(String s) { return s == null || s.isBlank(); }

    /** Index of the first phase that has not ended, or -1 when every phase is over. */
    public int target(List<Phase> list) {
        LocalDate today = LocalDate.now();
        for (int i = 0; i < list.size(); i++) if (!ended(list.get(i), today)) return i;
        return -1;
    }

    public List<GroupView> views(Recruitment r) {
        List<GroupView> out = new ArrayList<>();
        for (Map.Entry<String, List<Phase>> e : groups(r).entrySet()) {
            int t = target(e.getValue());
            List<PhaseView> pv = new ArrayList<>();
            for (int i = 0; i < e.getValue().size(); i++) {
                Phase p = e.getValue().get(i);
                Enums.PhaseState st = (t < 0 || i < t) ? Enums.PhaseState.DONE
                    : i == t ? (p.isAwaitedRelease() ? Enums.PhaseState.AWAITED : Enums.PhaseState.RUNNING) : Enums.PhaseState.WAITING;
                pv.add(new PhaseView(p, st));
            }
            out.add(new GroupView(e.getKey(), pv));
        }
        return out;
    }

    public boolean finished(Recruitment r) {
        if (r.getPhases().isEmpty()) return false;
        for (List<Phase> l : groups(r).values()) if (target(l) >= 0) return false;
        return true;
    }

    /** Short text such as "Constable: Admit Card awaited". */
    public String currentStatus(Recruitment r) {
        List<String> parts = new ArrayList<>();
        for (GroupView g : views(r)) {
            String s = "All phases completed";
            for (PhaseView v : g.phases()) {
                if (v.state() == Enums.PhaseState.AWAITED) { s = v.phase().getName() + " awaited"; break; }
                if (v.state() == Enums.PhaseState.RUNNING) { s = v.phase().getName() + " ongoing"; break; }
            }
            parts.add((g.name().isEmpty() ? "" : g.name() + ": ") + s);
        }
        return String.join(" · ", parts);
    }

    @Transactional(readOnly = true)
    public List<WatchItem> watchList() {
        LocalDate today = LocalDate.now();
        List<WatchItem> out = new ArrayList<>();
        for (Recruitment r : recs.findByStatus(Enums.RecruitmentStatus.ACTIVE)) {
            Set<Long> seen = new HashSet<>();
            for (List<Phase> l : groups(r).values()) {
                int t = target(l);
                if (t < 0) continue;
                Phase p = l.get(t);
                if (!p.isAwaitedRelease() || !seen.add(p.getId())) continue;
                double closeness = p.getExpectedDate() == null ? 0.4
                    : Math.max(0, Math.min(1, 1 - ChronoUnit.DAYS.between(today, p.getExpectedDate()) / 30.0));
                int score = (int) Math.round(priority.score(r) * 0.6 + closeness * 40);
                Enums.Priority lv = r.getPriorityOverride() != null ? r.getPriorityOverride() : PriorityService.level(score);
                long od = p.getExpectedDate() == null ? 0 : Math.max(0, ChronoUnit.DAYS.between(p.getExpectedDate(), today));
                out.add(new WatchItem(r, p, p.getGroupName(), score, lv, od, p.getMode() == Enums.TrackMode.MANUAL));
            }
        }
        out.sort((a, b) -> Integer.compare(b.score(), a.score()));
        return out;
    }

    // ----- actions an admin or editor can take on a phase -----

    @Transactional
    public void markReleased(Phase p, String by) {
        p.setStatus(Enums.PhaseStatus.COMPLETED);
        p.setActualDate(LocalDate.now());
        p.setLastCheckAt(Instant.now());
        p.setLastCheckResult("Released (confirmed by " + by + ")");
        phases.save(p);
        touch(p);
    }

    @Transactional
    public void postpone(Phase p, LocalDate newDate, String reason, String by) {
        PhaseDateChange c = new PhaseDateChange();
        c.setPhase(p); c.setOldDate(p.getExpectedDate()); c.setNewDate(newDate);
        c.setReason(Texts.cut(reason == null || reason.isBlank() ? "-" : reason, 300)); c.setChangedBy(by);
        changes.save(c);
        p.setExpectedDate(newDate);
        if (p.getStatus() == Enums.PhaseStatus.POSTPONED) p.setStatus(Enums.PhaseStatus.NOT_STARTED);
        phases.save(p);
        touch(p);
    }

    /** "I checked today and it is not out yet." Stops the same reminder for today and keeps a record. */
    @Transactional
    public void markChecked(Phase p, String by) {
        p.setLastCheckAt(Instant.now());
        p.setLastCheckResult("Checked manually by " + by + ": not released yet");
        phases.save(p);
        ScanLog l = new ScanLog();
        l.setKind("TRACK"); l.setPhaseId(p.getId()); l.setRecruitmentId(p.getRecruitment().getId());
        l.setSubject(Texts.cut(p.getRecruitment().getTitle() + " / " + p.getName(), 300)); l.setOk(true);
        l.setMessage("Manual check by " + by + ": not released yet");
        logs.save(l);
    }

    private void touch(Phase p) {
        Recruitment r = p.getRecruitment();
        r.setUpdatedAt(Instant.now());
        recs.save(r);
    }
}
