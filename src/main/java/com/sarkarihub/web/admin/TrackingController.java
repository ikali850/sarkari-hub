package com.sarkarihub.web.admin;

import com.sarkarihub.config.NotFoundException;
import com.sarkarihub.domain.*;
import com.sarkarihub.repo.PhaseRepository;
import com.sarkarihub.service.*;
import java.security.Principal;
import java.time.LocalDate;
import java.util.List;
import java.util.stream.Collectors;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** The tracking queue: every phase waiting for an official release, with actions for manual work. */
@Controller
@RequestMapping("/admin/tracking")
public class TrackingController {
    private final TrackingService tracking;
    private final PhaseRepository phases;
    private final TaskService tasks;
    private final CurrentUser current;

    public TrackingController(TrackingService tracking, PhaseRepository phases, TaskService tasks, CurrentUser current) {
        this.tracking = tracking; this.phases = phases; this.tasks = tasks; this.current = current;
    }

    @GetMapping
    public String queue(@RequestParam(required = false) String filter, @RequestParam(required = false) String q, Model m) {
        List<TrackingService.WatchItem> all = tracking.watchList();
        String needle = q == null ? "" : q.toLowerCase();
        List<TrackingService.WatchItem> list = all.stream()
            .filter(w -> needle.isEmpty() || (w.r().getTitle() + " " + w.p().getName() + " " + w.group()).toLowerCase().contains(needle))
            .filter(w -> filter == null || filter.isBlank() || ("overdue".equals(filter) && w.overdueDays() > 0)
                || ("manual".equals(filter) && w.manual()) || ("auto".equals(filter) && !w.manual()))
            .collect(Collectors.toList());
        m.addAttribute("items", list);
        m.addAttribute("filter", filter == null ? "" : filter);
        m.addAttribute("q", q == null ? "" : q);
        m.addAttribute("autoCount", all.stream().filter(w -> !w.manual()).count());
        m.addAttribute("manualCount", all.stream().filter(w -> w.manual()).count());
        m.addAttribute("overdueCount", all.stream().filter(w -> w.overdueDays() > 0).count());
        return "admin/tracking";
    }

    private Phase phase(Long id) { return phases.findById(id).orElseThrow(() -> new NotFoundException("Phase not found")); }

    @PostMapping("/phases/{id}/released")
    public String released(@PathVariable Long id, Principal p, RedirectAttributes ra) {
        tracking.markReleased(phase(id), current.get(p).getName());
        tasks.sync();
        ra.addFlashAttribute("msg", "Marked as released. The next phase is now tracked.");
        return "redirect:/admin/tracking";
    }

    @PostMapping("/phases/{id}/checked")
    public String checked(@PathVariable Long id, Principal p, RedirectAttributes ra) {
        tracking.markChecked(phase(id), current.get(p).getName());
        ra.addFlashAttribute("msg", "Noted: checked today, not released yet.");
        return "redirect:/admin/tracking";
    }

    @PostMapping("/phases/{id}/postpone")
    public String postpone(@PathVariable Long id, @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate newDate,
                           @RequestParam(required = false) String reason, Principal p, RedirectAttributes ra) {
        tracking.postpone(phase(id), newDate, reason, current.get(p).getName());
        ra.addFlashAttribute("msg", "Date changed and the change was recorded.");
        return "redirect:/admin/tracking";
    }
}
