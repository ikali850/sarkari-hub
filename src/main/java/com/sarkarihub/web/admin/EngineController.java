package com.sarkarihub.web.admin;

import com.sarkarihub.config.AppProperties;
import com.sarkarihub.engine.AdapterRegistry;
import com.sarkarihub.engine.ScanEngine;
import com.sarkarihub.repo.OrganizationRepository;
import com.sarkarihub.repo.ScanLogRepository;
import com.sarkarihub.service.TaskService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** Engine controls and the scan log (ADMIN only, see SecurityConfig). */
@Controller
@RequestMapping("/admin/engine")
public class EngineController {
    private final ScanEngine engine;
    private final ScanLogRepository logs;
    private final OrganizationRepository orgs;
    private final AppProperties props;
    private final AdapterRegistry adapters;
    private final TaskService tasks;

    public EngineController(ScanEngine engine, ScanLogRepository logs, OrganizationRepository orgs, AppProperties props,
                            AdapterRegistry adapters, TaskService tasks) {
        this.engine = engine; this.logs = logs; this.orgs = orgs; this.props = props; this.adapters = adapters; this.tasks = tasks;
    }

    @GetMapping
    public String page(Model m) {
        m.addAttribute("logs", logs.findTop200ByOrderByAtDesc());
        m.addAttribute("orgs", orgs.findAllByOrderByNameAsc());
        m.addAttribute("cfg", props.getEngine());
        m.addAttribute("adapterTypes", adapters.types());
        return "admin/engine";
    }

    @PostMapping("/scan-all")
    public String scanAll(@RequestParam(defaultValue = "false") boolean force, RedirectAttributes ra) {
        ra.addFlashAttribute("msg", "Organization scan: " + engine.scanAllDue(force));
        return "redirect:/admin/engine";
    }

    @PostMapping("/scan/{orgId}")
    public String scanOne(@PathVariable Long orgId, RedirectAttributes ra) {
        ra.addFlashAttribute("msg", "Scan result: " + engine.scanOrganization(orgId, true));
        return "redirect:/admin/engine";
    }

    @PostMapping("/track-all")
    public String trackAll(@RequestParam(defaultValue = "false") boolean force, RedirectAttributes ra) {
        ra.addFlashAttribute("msg", "Phase tracking: " + engine.trackAllDue(force));
        return "redirect:/admin/tracking";
    }

    @PostMapping("/track/{phaseId}")
    public String trackOne(@PathVariable Long phaseId, RedirectAttributes ra) {
        ra.addFlashAttribute("msg", "Check result: " + engine.trackPhase(phaseId));
        tasks.sync();
        return "redirect:/admin/tracking";
    }
}
