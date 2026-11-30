package com.sarkarihub.web.admin;

import com.sarkarihub.domain.*;
import com.sarkarihub.repo.*;
import com.sarkarihub.service.*;
import java.security.Principal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
public class DashboardController {
    private final RecruitmentRepository recs;
    private final TaskRepository tasks;
    private final AlertRepository alerts;
    private final TrackingService tracking;
    private final CalendarService calendar;
    private final CurrentUser current;

    public DashboardController(RecruitmentRepository recs, TaskRepository tasks, AlertRepository alerts, TrackingService tracking,
                               CalendarService calendar, CurrentUser current) {
        this.recs = recs; this.tasks = tasks; this.alerts = alerts; this.tracking = tracking; this.calendar = calendar; this.current = current;
    }

    @GetMapping("/admin")
    public String dashboard(Principal principal, Model m) {
        AppUser me = current.get(principal);
        List<TrackingService.WatchItem> watch = tracking.watchList();
        List<Recruitment> active = recs.findByStatus(Enums.RecruitmentStatus.ACTIVE);
        m.addAttribute("me", me);
        m.addAttribute("activeCount", active.size());
        m.addAttribute("draftCount", recs.countByStatus(Enums.RecruitmentStatus.DRAFT));
        m.addAttribute("watch", watch.size() > 8 ? watch.subList(0, 8) : watch);
        m.addAttribute("watchCount", watch.size());
        m.addAttribute("overdueCount", watch.stream().filter(w -> w.overdueDays() > 0).count());
        m.addAttribute("manualCount", watch.stream().filter(w -> w.manual()).count());
        m.addAttribute("ready", active.stream().filter(tracking::finished).toList());
        m.addAttribute("myTasks", tasks.findByAssigneeIdAndStatusNotOrderByDueDateAsc(me.getId(), Enums.TaskStatus.DONE));
        m.addAttribute("newAlerts", alerts.findByStatusOrderByCreatedAtDesc(Enums.AlertStatus.NEW));
        m.addAttribute("panel", calendar.today());
        m.addAttribute("today", LocalDate.now());
        return "admin/dashboard";
    }

    @GetMapping("/admin/calendar")
    public String calendarPage(@RequestParam(required = false) String month, Model m) {
        YearMonth ym;
        try { ym = month == null ? YearMonth.now() : YearMonth.parse(month); } catch (Exception e) { ym = YearMonth.now(); }
        m.addAttribute("month", ym);
        m.addAttribute("prev", ym.minusMonths(1).toString());
        m.addAttribute("next", ym.plusMonths(1).toString());
        m.addAttribute("weeks", calendar.month(ym));
        m.addAttribute("panel", calendar.today());
        return "admin/calendar";
    }

    @GetMapping("/admin/login")
    public String login() { return "admin/login"; }

    @GetMapping("/admin/help")
    public String help() { return "admin/help"; }
}
