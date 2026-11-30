package com.sarkarihub.service;

import com.sarkarihub.domain.*;
import com.sarkarihub.repo.*;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.TemporalAdjusters;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Builds the admin calendar: what starts, ends or is expected, and which tasks are due. */
@Service
public class CalendarService {
    public record Event(LocalDate date, String title, String kind, Long recruitmentId) {}
    public record Day(LocalDate date, boolean inMonth, boolean today, List<Event> events) {}
    public record Today(List<Event> today, List<Event> next7, List<TrackingService.WatchItem> overdue) {}

    private final RecruitmentRepository recs;
    private final TaskRepository tasks;
    private final TrackingService tracking;

    public CalendarService(RecruitmentRepository recs, TaskRepository tasks, TrackingService tracking) {
        this.recs = recs; this.tasks = tasks; this.tracking = tracking;
    }

    @Transactional(readOnly = true)
    public List<Event> events(LocalDate from, LocalDate to) {
        List<Event> out = new ArrayList<>();
        for (Recruitment r : recs.findAll()) {
            if (r.getStatus() != Enums.RecruitmentStatus.ACTIVE && r.getStatus() != Enums.RecruitmentStatus.DRAFT) continue;
            String t = Texts.cut(r.getTitle(), 38);
            for (Phase p : r.getPhases()) {
                String g = p.getGroupName().isBlank() ? "" : " (" + p.getGroupName() + ")";
                if (in(p.getStartDate(), from, to)) out.add(new Event(p.getStartDate(), p.getName() + " starts" + g + ": " + t, "start", r.getId()));
                if (p.getStatus() == Enums.PhaseStatus.COMPLETED) {
                    if (in(p.getActualDate(), from, to)) out.add(new Event(p.getActualDate(), p.getName() + " done" + g + ": " + t, "done", r.getId()));
                } else if (in(p.getExpectedDate(), from, to)) {
                    out.add(new Event(p.getExpectedDate(), p.getName() + (p.isAwaitedRelease() ? " expected" : " ends") + g + ": " + t,
                        p.isAwaitedRelease() ? "expected" : "end", r.getId()));
                }
            }
        }
        for (Task k : tasks.findByDueDateBetweenAndStatusNot(from, to, Enums.TaskStatus.DONE))
            if (k.getAutoKey() == null) out.add(new Event(k.getDueDate(), "Task: " + k.getTitle(), "task", k.getRecruitment() == null ? null : k.getRecruitment().getId()));
        out.sort(Comparator.comparing(Event::date));
        return out;
    }

    private static boolean in(LocalDate d, LocalDate from, LocalDate to) { return d != null && !d.isBefore(from) && !d.isAfter(to); }

    @Transactional(readOnly = true)
    public List<List<Day>> month(YearMonth ym) {
        LocalDate start = ym.atDay(1).with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        LocalDate end = ym.atEndOfMonth().with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY));
        Map<LocalDate, List<Event>> by = new HashMap<>();
        for (Event e : events(start, end)) by.computeIfAbsent(e.date(), k -> new ArrayList<>()).add(e);
        List<List<Day>> weeks = new ArrayList<>();
        LocalDate today = LocalDate.now();
        for (LocalDate d = start; !d.isAfter(end); d = d.plusDays(7)) {
            List<Day> w = new ArrayList<>();
            for (int i = 0; i < 7; i++) {
                LocalDate x = d.plusDays(i);
                w.add(new Day(x, x.getMonth() == ym.getMonth(), x.equals(today), by.getOrDefault(x, List.of())));
            }
            weeks.add(w);
        }
        return weeks;
    }

    @Transactional(readOnly = true)
    public Today today() {
        LocalDate t = LocalDate.now();
        List<Event> all = events(t, t.plusDays(7));
        List<Event> now = new ArrayList<>(), next = new ArrayList<>();
        for (Event e : all) (e.date().equals(t) ? now : next).add(e);
        List<TrackingService.WatchItem> od = new ArrayList<>();
        for (TrackingService.WatchItem w : tracking.watchList()) if (w.overdueDays() > 0) od.add(w);
        return new Today(now, next, od);
    }
}
