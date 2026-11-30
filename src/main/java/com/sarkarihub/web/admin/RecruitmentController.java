package com.sarkarihub.web.admin;

import com.sarkarihub.config.NotFoundException;
import com.sarkarihub.domain.*;
import com.sarkarihub.repo.*;
import com.sarkarihub.service.*;
import jakarta.validation.Valid;
import java.security.Principal;
import java.time.LocalDate;
import org.springframework.data.domain.Page;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/admin/recruitments")
public class RecruitmentController {
    private final RecruitmentService svc;
    private final TrackingService tracking;
    private final TaskService tasks;
    private final OrganizationRepository orgs;
    private final AppUserRepository users;
    private final PhaseDateChangeRepository changes;
    private final CurrentUser current;

    public RecruitmentController(RecruitmentService svc, TrackingService tracking, TaskService tasks, OrganizationRepository orgs,
                                 AppUserRepository users, PhaseDateChangeRepository changes, CurrentUser current) {
        this.svc = svc; this.tracking = tracking; this.tasks = tasks; this.orgs = orgs; this.users = users; this.changes = changes; this.current = current;
    }

    @InitBinder("recruitment")
    void recBinder(WebDataBinder b) {
        b.setAllowedFields("title", "advertisementNo", "year", "vacancies", "summary", "manualCategory", "trendingRank", "priorityOverride");
    }
    @InitBinder("phase")
    void phaseBinder(WebDataBinder b) {
        b.setAllowedFields("name", "groupName", "sortOrder", "status", "startDate", "expectedDate", "actualDate", "awaitedRelease", "mode", "sourceUrl");
    }
    @InitBinder("section")
    void sectionBinder(WebDataBinder b) { b.setAllowedFields("heading", "headingStyle", "bodyHtml", "sortOrder", "visible"); }
    @InitBinder("source")
    void sourceBinder(WebDataBinder b) { b.setAllowedFields("label", "url"); }

    private Phase phase(Recruitment r, Long pid) {
        return r.getPhases().stream().filter(p -> p.getId().equals(pid)).findFirst().orElseThrow(() -> new NotFoundException("Phase not found"));
    }

    // ---------- list and create ----------
    @GetMapping
    public String list(@RequestParam(required = false) String q, @RequestParam(required = false) Long org,
                       @RequestParam(required = false) Enums.RecruitmentStatus status, @RequestParam(defaultValue = "0") int page, Model m) {
        Page<Recruitment> p = svc.search(q, org, status, page, 15);
        m.addAttribute("page", p);
        m.addAttribute("q", q == null ? "" : q);
        m.addAttribute("org", org);
        m.addAttribute("status", status);
        m.addAttribute("orgs", orgs.findAllByOrderByNameAsc());
        m.addAttribute("statuses", Enums.RecruitmentStatus.values());
        return "admin/recruitments";
    }

    private void formData(Model m) {
        m.addAttribute("orgs", orgs.findAllByOrderByNameAsc());
        m.addAttribute("editors", users.findByEnabledTrueOrderByName());
        m.addAttribute("priorities", Enums.Priority.values());
    }

    @GetMapping("/new")
    public String form(@RequestParam(required = false) Long org, Model m) {
        m.addAttribute("recruitment", new Recruitment());
        m.addAttribute("organizationId", org);
        formData(m);
        return "admin/recruitment-new";
    }

    @PostMapping
    public String create(@Valid @ModelAttribute("recruitment") Recruitment f, BindingResult br, @RequestParam(required = false) Long organizationId,
                         @RequestParam(required = false) Long editorId, @RequestParam(defaultValue = "std") String template,
                         @RequestParam(defaultValue = "false") boolean confirmDuplicate, Model m, RedirectAttributes ra) {
        if (organizationId == null) br.reject("org", "Choose an organization");
        if (!br.hasErrors() && !confirmDuplicate)
            svc.findDuplicate(organizationId, f.getTitle(), f.getAdvertisementNo(), f.getYear(), null)
                .ifPresent(d -> br.reject("duplicate", "Possible duplicate of: " + d.getTitle() + ". Tick the box to create it anyway."));
        if (br.hasErrors()) { m.addAttribute("organizationId", organizationId); formData(m); return "admin/recruitment-new"; }
        Recruitment r = svc.create(f, organizationId, editorId, template);
        ra.addFlashAttribute("msg", "Recruitment created. Add official sources, check the phases and write the sections.");
        return "redirect:/admin/recruitments/" + r.getId();
    }

    // ---------- detail ----------
    private void detailData(Model m, Recruitment r) {
        m.addAttribute("rec", r);
        m.addAttribute("views", tracking.views(r));
        m.addAttribute("finished", tracking.finished(r));
        m.addAttribute("changes", changes.findByPhaseRecruitmentIdOrderByChangedAtDesc(r.getId()));
        m.addAttribute("statuses", Enums.PhaseStatus.values());
        m.addAttribute("modes", Enums.TrackMode.values());
        formData(m);
    }

    @GetMapping("/{id}")
    public String detail(@PathVariable Long id, Model m) {
        Recruitment r = svc.get(id);
        m.addAttribute("recruitment", r);
        detailData(m, r);
        return "admin/recruitment";
    }

    @PostMapping("/{id}")
    public String update(@PathVariable Long id, @Valid @ModelAttribute("recruitment") Recruitment f, BindingResult br,
                         @RequestParam Long organizationId, @RequestParam(required = false) Long editorId,
                         @RequestParam(defaultValue = "false") boolean confirmDuplicate, Model m, RedirectAttributes ra) {
        Recruitment r = svc.get(id);
        if (!br.hasErrors() && !confirmDuplicate)
            svc.findDuplicate(organizationId, f.getTitle(), f.getAdvertisementNo(), f.getYear(), id)
                .ifPresent(d -> br.reject("duplicate", "Possible duplicate of: " + d.getTitle() + ". Tick the box to save anyway."));
        if (br.hasErrors()) { detailData(m, r); return "admin/recruitment"; }
        svc.update(r, f, organizationId, editorId);
        ra.addFlashAttribute("msg", "Saved.");
        return "redirect:/admin/recruitments/" + id;
    }

    // ---------- sources ----------
    @PostMapping("/{id}/sources")
    public String addSource(@PathVariable Long id, @Valid @ModelAttribute("source") RecruitmentSource f, BindingResult br, RedirectAttributes ra) {
        if (br.hasErrors()) { AdminSupport.flashErrors(ra, br); return "redirect:/admin/recruitments/" + id; }
        svc.addSource(svc.get(id), f);
        ra.addFlashAttribute("msg", "Source added. The tracker will read it.");
        return "redirect:/admin/recruitments/" + id;
    }

    @PostMapping("/{id}/sources/{sid}/delete")
    public String deleteSource(@PathVariable Long id, @PathVariable Long sid) {
        svc.deleteSource(svc.get(id), sid);
        return "redirect:/admin/recruitments/" + id;
    }

    // ---------- phases ----------
    @PostMapping("/{id}/phases")
    public String addPhase(@PathVariable Long id, @Valid @ModelAttribute("phase") Phase f, BindingResult br, RedirectAttributes ra) {
        if (br.hasErrors()) { AdminSupport.flashErrors(ra, br); return "redirect:/admin/recruitments/" + id; }
        svc.addPhase(svc.get(id), f);
        tasks.sync();
        ra.addFlashAttribute("msg", "Phase added.");
        return "redirect:/admin/recruitments/" + id + "#phases";
    }

    @PostMapping("/{id}/phases/template")
    public String template(@PathVariable Long id, @RequestParam String template, @RequestParam(defaultValue = "") String group, RedirectAttributes ra) {
        if (("group".equals(template) || "premain".equals(template)) && group.isBlank()) {
            ra.addFlashAttribute("error", "Enter the post or group name (for example Constable).");
        } else {
            svc.applyTemplate(svc.get(id), template, group);
            tasks.sync();
            ra.addFlashAttribute("msg", "Phases added.");
        }
        return "redirect:/admin/recruitments/" + id + "#phases";
    }

    @PostMapping("/{id}/phases/{pid}")
    public String updatePhase(@PathVariable Long id, @PathVariable Long pid, @Valid @ModelAttribute("phase") Phase f, BindingResult br,
                              Principal principal, RedirectAttributes ra) {
        if (br.hasErrors()) { AdminSupport.flashErrors(ra, br); return "redirect:/admin/recruitments/" + id + "#phases"; }
        svc.updatePhase(phase(svc.get(id), pid), f, current.get(principal).getName());
        tasks.sync();
        ra.addFlashAttribute("msg", "Phase saved.");
        return "redirect:/admin/recruitments/" + id + "#phases";
    }

    @PostMapping("/{id}/phases/{pid}/released")
    public String released(@PathVariable Long id, @PathVariable Long pid, Principal principal, RedirectAttributes ra) {
        tracking.markReleased(phase(svc.get(id), pid), current.get(principal).getName());
        tasks.sync();
        ra.addFlashAttribute("msg", "Marked as released.");
        return "redirect:/admin/recruitments/" + id + "#phases";
    }

    @PostMapping("/{id}/phases/{pid}/postpone")
    public String postpone(@PathVariable Long id, @PathVariable Long pid, @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate newDate,
                           @RequestParam(required = false) String reason, Principal principal, RedirectAttributes ra) {
        tracking.postpone(phase(svc.get(id), pid), newDate, reason, current.get(principal).getName());
        tasks.sync();
        ra.addFlashAttribute("msg", "Date changed and recorded.");
        return "redirect:/admin/recruitments/" + id + "#phases";
    }

    @PostMapping("/{id}/phases/{pid}/delete")
    public String deletePhase(@PathVariable Long id, @PathVariable Long pid, RedirectAttributes ra) {
        svc.deletePhase(svc.get(id), pid);
        tasks.sync();
        ra.addFlashAttribute("msg", "Phase deleted.");
        return "redirect:/admin/recruitments/" + id + "#phases";
    }

    // ---------- sections ----------
    @PostMapping("/{id}/sections")
    public String addSection(@PathVariable Long id, @Valid @ModelAttribute("section") Section f, BindingResult br, RedirectAttributes ra) {
        if (br.hasErrors()) { AdminSupport.flashErrors(ra, br); return "redirect:/admin/recruitments/" + id + "#sections"; }
        svc.saveSection(svc.get(id), null, f);
        ra.addFlashAttribute("msg", "Section added.");
        return "redirect:/admin/recruitments/" + id + "#sections";
    }

    @PostMapping("/{id}/sections/{sid}")
    public String saveSection(@PathVariable Long id, @PathVariable Long sid, @Valid @ModelAttribute("section") Section f, BindingResult br, RedirectAttributes ra) {
        if (br.hasErrors()) { AdminSupport.flashErrors(ra, br); return "redirect:/admin/recruitments/" + id + "#sections"; }
        svc.saveSection(svc.get(id), sid, f);
        ra.addFlashAttribute("msg", "Section saved.");
        return "redirect:/admin/recruitments/" + id + "#sections";
    }

    @PostMapping("/{id}/sections/{sid}/delete")
    public String deleteSection(@PathVariable Long id, @PathVariable Long sid, RedirectAttributes ra) {
        svc.deleteSection(svc.get(id), sid);
        ra.addFlashAttribute("msg", "Section deleted.");
        return "redirect:/admin/recruitments/" + id + "#sections";
    }

    // ---------- publish, complete, delete ----------
    @PostMapping("/{id}/publish")
    @PreAuthorize("hasRole('ADMIN')")
    public String publish(@PathVariable Long id, @RequestParam boolean publish, RedirectAttributes ra) {
        Recruitment r = svc.get(id);
        if (publish && r.getSources().isEmpty()) {
            ra.addFlashAttribute("error", "Add at least one official source before publishing.");
            return "redirect:/admin/recruitments/" + id;
        }
        if (publish && r.getPhases().isEmpty()) {
            ra.addFlashAttribute("error", "Add the tracking phases before publishing.");
            return "redirect:/admin/recruitments/" + id;
        }
        svc.publish(r, publish);
        tasks.sync();
        ra.addFlashAttribute("msg", publish ? "Published. Tracking is active." : "Hidden from the public site.");
        return "redirect:/admin/recruitments/" + id;
    }

    @PostMapping("/{id}/complete")
    public String complete(@PathVariable Long id, @RequestParam(defaultValue = "false") boolean archive, RedirectAttributes ra) {
        svc.complete(svc.get(id), archive);
        tasks.sync();
        ra.addFlashAttribute("msg", archive ? "Completed and archived. Tracking stopped." : "Marked completed. Tracking stopped.");
        return "redirect:/admin/recruitments/" + id;
    }

    @PostMapping("/{id}/reopen")
    public String reopen(@PathVariable Long id, RedirectAttributes ra) {
        svc.reopen(svc.get(id));
        tasks.sync();
        ra.addFlashAttribute("msg", "Reopened. Tracking is active again.");
        return "redirect:/admin/recruitments/" + id;
    }

    @PostMapping("/{id}/delete")
    @PreAuthorize("hasRole('ADMIN')")
    public String delete(@PathVariable Long id, RedirectAttributes ra) {
        svc.delete(id);
        ra.addFlashAttribute("msg", "Recruitment deleted.");
        return "redirect:/admin/recruitments";
    }
}
