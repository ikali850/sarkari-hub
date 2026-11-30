package com.sarkarihub.web.admin;

import com.sarkarihub.config.NotFoundException;
import com.sarkarihub.domain.*;
import com.sarkarihub.engine.AdapterRegistry;
import com.sarkarihub.engine.UrlGuard;
import com.sarkarihub.repo.*;
import com.sarkarihub.service.Texts;
import jakarta.validation.Valid;
import java.io.IOException;
import java.util.List;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/admin/orgs")
public class OrganizationController {
    private final OrganizationRepository orgs;
    private final OrganizationSourceRepository sources;
    private final RecruitmentRepository recs;
    private final AdapterRegistry adapters;

    public OrganizationController(OrganizationRepository orgs, OrganizationSourceRepository sources,
            RecruitmentRepository recs, AdapterRegistry adapters) {
        this.orgs = orgs;
        this.sources = sources;
        this.recs = recs;
        this.adapters = adapters;
    }

    @InitBinder("org")
    void orgBinder(WebDataBinder b) {
        b.setAllowedFields("name", "shortName", "type", "state", "mobile", "email", "address",
                "organizationDescription", "website", "importance", "monitoringEnabled", "scanFrequency");
    }

    @InitBinder("source")
    void sourceBinder(WebDataBinder b) {
        b.setAllowedFields("label", "url", "type", "itemSelector", "adapterType", "enabled");
    }

    private Organization get(Long id) {
        return orgs.findById(id).orElseThrow(() -> new NotFoundException("Organization not found"));
    }

    @GetMapping
    public String list(@RequestParam(required = false) String q, Model m) {
        String n = q == null ? "" : q.toLowerCase();
        List<Organization> l = orgs.findAllByOrderByNameAsc().stream()
                .filter(o -> n.isEmpty()
                        || (o.getName() + " " + o.getShortName() + " " + o.getState()).toLowerCase().contains(n))
                .toList();
        m.addAttribute("orgs", l);
        m.addAttribute("q", q == null ? "" : q);
        return "admin/orgs";
    }

    @GetMapping("/new")
    @PreAuthorize("hasRole('ADMIN')")
    public String form(Model m) {
        m.addAttribute("org", new Organization());
        m.addAttribute("isNew", true);
        return "admin/org-form";
    }

    @GetMapping("/{id}/edit")
    public String edit(@PathVariable Long id, Model m) {
        m.addAttribute("org", get(id));
        m.addAttribute("isNew", false);
        return "admin/org-form";
    }

    @PostMapping
    public String create(@Valid @ModelAttribute("org") Organization f, BindingResult br, Model m,
            RedirectAttributes ra) {
        if (!br.hasErrors() && orgs.findByShortNameIgnoreCase(f.getShortName()).isPresent())
            br.rejectValue("shortName", "dup", "Short name already exists");
        if (br.hasErrors()) {
            m.addAttribute("isNew", true);
            return "admin/org-form";
        }
        f.setSlug(Texts.uniqueSlug(f.getShortName(), orgs::existsBySlug));
        Organization o = orgs.save(f);
        ra.addFlashAttribute("msg", "Organization created. Add the URLs the scanner should read.");
        return "redirect:/admin/orgs/" + o.getId();
    }

    @PostMapping("/{id}")
    public String update(@PathVariable Long id, @Valid @ModelAttribute("org") Organization f, BindingResult br, Model m,
            RedirectAttributes ra) {
        Organization o = get(id);
        orgs.findByShortNameIgnoreCase(f.getShortName() == null ? "" : f.getShortName())
                .filter(x -> !x.getId().equals(id))
                .ifPresent(x -> br.rejectValue("shortName", "dup", "Short name already exists"));
        if (br.hasErrors()) {
            f.setId(id);
            m.addAttribute("isNew", false);
            return "admin/org-form";
        }
        o.setName(f.getName().trim());
        o.setShortName(f.getShortName().trim());
        o.setType(f.getType());
        o.setState(f.getState());
        o.setWebsite(f.getWebsite());
        o.setImportance(f.getImportance());
        o.setMonitoringEnabled(f.isMonitoringEnabled());
        o.setScanFrequency(f.getScanFrequency());
        o.setMobile(f.getMobile());
        o.setEmail(f.getEmail());
        o.setAddress(f.getAddress());
        o.setOrganizationDescription(f.getOrganizationDescription());
        orgs.save(o);
        ra.addFlashAttribute("msg", "Organization saved.");
        return "redirect:/admin/orgs/" + id;
    }

    /**
     * Organization page: its sources and all of its recruitments with their
     * tracking status.
     */
    @GetMapping("/{id}")
    public String detail(@PathVariable Long id, Model m) {
        m.addAttribute("org", get(id));
        m.addAttribute("recs", recs.findByOrganizationIdOrderByUpdatedAtDesc(id));
        m.addAttribute("adapterTypes", adapters.types());
        return "admin/org-detail";
    }

    @PostMapping("/{id}/delete")
    public String delete(@PathVariable Long id, RedirectAttributes ra) {
        if (!recs.findByOrganizationId(id).isEmpty()) {
            ra.addFlashAttribute("error", "This organization has recruitments. Move or delete them first.");
            return "redirect:/admin/orgs/" + id;
        }
        orgs.delete(get(id));
        ra.addFlashAttribute("msg", "Organization deleted.");
        return "redirect:/admin/orgs";
    }

    @PostMapping("/{id}/sources")
    public String addSource(@PathVariable Long id, @Valid @ModelAttribute("source") OrganizationSource f,
            BindingResult br, RedirectAttributes ra) {
        Organization o = get(id);
        if (!br.hasErrors()) {
            try {
                UrlGuard.assertPublicHttp(f.getUrl());
            } catch (IOException e) {
                br.rejectValue("url", "bad", "URL not allowed: " + e.getMessage());
            }
        }
        if (br.hasErrors()) {
            AdminSupport.flashErrors(ra, br);
            return "redirect:/admin/orgs/" + id;
        }
        f.setId(null);
        f.setOrganization(o);
        if (f.getItemSelector() == null || f.getItemSelector().isBlank())
            f.setItemSelector("a[href]");
        if (f.getAdapterType() == null || f.getAdapterType().isBlank())
            f.setAdapterType("GENERIC_HTML");
        sources.save(f);
        ra.addFlashAttribute("msg", "Source added.");
        return "redirect:/admin/orgs/" + id;
    }

    @PostMapping("/{id}/sources/{sid}")
    public String updateSource(@PathVariable Long id, @PathVariable Long sid,
            @Valid @ModelAttribute("source") OrganizationSource f,
            BindingResult br, RedirectAttributes ra) {
        OrganizationSource s = sources.findById(sid).filter(x -> x.getOrganization().getId().equals(id))
                .orElseThrow(() -> new NotFoundException("Source"));
        if (!br.hasErrors()) {
            try {
                UrlGuard.assertPublicHttp(f.getUrl());
            } catch (IOException e) {
                br.rejectValue("url", "bad", "URL not allowed: " + e.getMessage());
            }
        }
        if (br.hasErrors()) {
            AdminSupport.flashErrors(ra, br);
            return "redirect:/admin/orgs/" + id;
        }
        s.setLabel(f.getLabel());
        s.setUrl(f.getUrl());
        s.setType(f.getType());
        s.setEnabled(f.isEnabled());
        s.setItemSelector(
                f.getItemSelector() == null || f.getItemSelector().isBlank() ? "a[href]" : f.getItemSelector());
        s.setAdapterType(
                f.getAdapterType() == null || f.getAdapterType().isBlank() ? "GENERIC_HTML" : f.getAdapterType());
        s.setLastHash(null); // force a fresh read after a change
        sources.save(s);
        ra.addFlashAttribute("msg", "Source saved.");
        return "redirect:/admin/orgs/" + id;
    }

    @PostMapping("/{id}/sources/{sid}/delete")
    public String deleteSource(@PathVariable Long id, @PathVariable Long sid, RedirectAttributes ra) {
        OrganizationSource s = sources.findById(sid).filter(x -> x.getOrganization().getId().equals(id))
                .orElseThrow(() -> new NotFoundException("Source"));
        Organization o = get(id);
        o.getSources().remove(s);
        orgs.save(o);
        ra.addFlashAttribute("msg", "Source removed.");
        return "redirect:/admin/orgs/" + id;
    }
}
