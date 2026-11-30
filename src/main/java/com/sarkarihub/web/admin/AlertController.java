package com.sarkarihub.web.admin;

import com.sarkarihub.domain.*;
import com.sarkarihub.repo.*;
import com.sarkarihub.service.*;
import java.security.Principal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/admin")
public class AlertController {
    private final AlertRepository alerts;
    private final SeenItemRepository seen;
    private final RecruitmentRepository recs;
    private final AlertService service;
    private final CurrentUser current;

    public AlertController(AlertRepository alerts, SeenItemRepository seen, RecruitmentRepository recs, AlertService service, CurrentUser current) {
        this.alerts = alerts; this.seen = seen; this.recs = recs; this.service = service; this.current = current;
    }

    @GetMapping("/alerts")
    public String list(Model m) {
        m.addAttribute("newAlerts", alerts.findByStatusOrderByCreatedAtDesc(Enums.AlertStatus.NEW));
        m.addAttribute("resolved", alerts.findTop50ByStatusNotOrderByCreatedAtDesc(Enums.AlertStatus.NEW));
        m.addAttribute("allRecs", recs.findAll());
        return "admin/alerts";
    }

    @PostMapping("/alerts/{id}/create")
    public String create(@PathVariable Long id, Principal p, RedirectAttributes ra) {
        Recruitment r = service.acceptNew(id, current.get(p));
        ra.addFlashAttribute("msg", "Draft recruitment created with default phases. Verify the notice and fill the details.");
        return "redirect:/admin/recruitments/" + r.getId();
    }

    @PostMapping("/alerts/{id}/existing")
    public String existing(@PathVariable Long id, @RequestParam Long recruitmentId, Principal p, RedirectAttributes ra) {
        service.addToExisting(id, recruitmentId, current.get(p));
        ra.addFlashAttribute("msg", "Added to the recruitment as a verification task.");
        return "redirect:/admin/alerts";
    }

    @PostMapping("/alerts/{id}/phase")
    public String phase(@PathVariable Long id, Principal p, RedirectAttributes ra) {
        service.acceptPhase(id, current.get(p));
        ra.addFlashAttribute("msg", "Phase marked as released. The next phase is now tracked.");
        return "redirect:/admin/alerts";
    }

    @PostMapping("/alerts/{id}/ignore")
    public String ignore(@PathVariable Long id, @RequestParam(required = false) String reason, Principal p, RedirectAttributes ra) {
        service.ignore(id, reason, current.get(p));
        ra.addFlashAttribute("msg", "Ignored and remembered. It will not appear again.");
        return "redirect:/admin/alerts";
    }

    @GetMapping("/archive")
    public String archive(Model m) {
        m.addAttribute("items", seen.findTop300ByOrderByFirstSeenAtDesc());
        return "admin/archive";
    }

    @PostMapping("/archive/{id}/restore")
    public String restore(@PathVariable Long id, RedirectAttributes ra) {
        service.restore(id);
        ra.addFlashAttribute("msg", "Restored. It can appear in a future scan again.");
        return "redirect:/admin/archive";
    }
}
