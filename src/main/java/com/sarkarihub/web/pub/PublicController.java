package com.sarkarihub.web.pub;

import com.sarkarihub.config.AppProperties;
import com.sarkarihub.config.NotFoundException;
import com.sarkarihub.domain.*;
import com.sarkarihub.repo.*;
import com.sarkarihub.service.*;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import java.util.*;
import java.util.stream.Collectors;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** The public website: home, categories, search, organizations, post page with the timeline, comments and contact. */
@Controller
public class PublicController {

    public record Pager(List<Recruitment> items, int page, int pages, int total) {}

    private final RecruitmentService svc;
    private final TrackingService tracking;
    private final RecruitmentRepository recs;
    private final OrganizationRepository orgs;
    private final CommentRepository comments;
    private final ContactMessageRepository messages;
    private final PhaseDateChangeRepository changes;
    private final AppProperties props;

    public PublicController(RecruitmentService svc, TrackingService tracking, RecruitmentRepository recs, OrganizationRepository orgs,
                            CommentRepository comments, ContactMessageRepository messages, PhaseDateChangeRepository changes, AppProperties props) {
        this.svc = svc; this.tracking = tracking; this.recs = recs; this.orgs = orgs; this.comments = comments;
        this.messages = messages; this.changes = changes; this.props = props;
    }

    @InitBinder("comment")
    void commentBinder(WebDataBinder b) { b.setAllowedFields("name", "text"); }
    @InitBinder("contact")
    void contactBinder(WebDataBinder b) { b.setAllowedFields("name", "email", "subject", "message"); }

    private Pager page(List<Recruitment> all, int page) {
        int size = props.getUi().getPerPage();
        int pages = Math.max(1, (int) Math.ceil(all.size() / (double) size));
        int p = Math.min(Math.max(page, 0), pages - 1);
        return new Pager(all.subList(p * size, Math.min(all.size(), (p + 1) * size)), p, pages, all.size());
    }

    // ---------- home ----------
    @GetMapping("/")
    public String home(Model m) {
        Map<Enums.PostCategory, List<Recruitment>> boxes = new LinkedHashMap<>();
        for (Enums.PostCategory c : Enums.PostCategory.values()) {
            List<Recruitment> l = svc.byCategory(c);
            if (!l.isEmpty()) boxes.put(c, l.size() > props.getUi().getHomeBoxSize() ? l.subList(0, props.getUi().getHomeBoxSize()) : l);
        }
        m.addAttribute("boxes", boxes);
        m.addAttribute("trending", svc.trending(props.getUi().getTrendingSize()));
        m.addAttribute("closing", svc.closing(10));
        return "public/home";
    }

    @GetMapping("/category/{slug}")
    public String category(@PathVariable String slug, @RequestParam(defaultValue = "0") int page, Model m) {
        Enums.PostCategory c = Enums.PostCategory.bySlug(slug);
        if (c == null) throw new NotFoundException("Category not found");
        m.addAttribute("title", c.getLabel());
        m.addAttribute("pager", page(svc.byCategory(c), page));
        m.addAttribute("base", "/category/" + slug);
        m.addAttribute("trending", svc.trending(6));
        return "public/list";
    }

    @GetMapping("/search")
    public String search(@RequestParam(defaultValue = "") String q, @RequestParam(defaultValue = "0") int page, Model m) {
        String n = Texts.cut(q.trim(), 80).toLowerCase();
        List<Recruitment> l = n.isEmpty() ? List.of() : svc.publicList().stream()
            .filter(r -> (r.getTitle() + " " + r.getOrganization().getShortName() + " " + r.getOrganization().getName() + " " + (r.getAdvertisementNo() == null ? "" : r.getAdvertisementNo()))
                .toLowerCase().contains(n)).collect(Collectors.toList());
        m.addAttribute("title", "Search results for \"" + Texts.cut(q.trim(), 80) + "\"");
        m.addAttribute("pager", page(l, page));
        m.addAttribute("base", "/search");
        m.addAttribute("q", Texts.cut(q.trim(), 80));
        m.addAttribute("trending", svc.trending(6));
        return "public/list";
    }

    // ---------- organizations ----------
    @GetMapping("/organizations")
    public String organizations(Model m) {
        Map<Long, Long> counts = new HashMap<>();
        for (Recruitment r : svc.publicList()) counts.merge(r.getOrganization().getId(), 1L, Long::sum);
        m.addAttribute("orgs", orgs.findAllByOrderByNameAsc().stream().filter(o -> counts.containsKey(o.getId())).toList());
        m.addAttribute("counts", counts);
        return "public/organizations";
    }

    @GetMapping("/organization/{slug}")
    public String organization(@PathVariable String slug, Model m) {
        Organization o = orgs.findBySlug(slug).orElseThrow(() -> new NotFoundException("Organization not found"));
        List<Recruitment> l = recs.findByOrganizationIdOrderByUpdatedAtDesc(o.getId()).stream()
            .filter(r -> r.isPublished() && r.getStatus() != Enums.RecruitmentStatus.DRAFT).toList();
        m.addAttribute("org", o);
        m.addAttribute("items", l);
        return "public/organization";
    }

    // ---------- post ----------
    @GetMapping("/job/{slug}")
    public String post(@PathVariable String slug, HttpSession session, Model m) {
        Recruitment r = recs.findBySlug(slug).filter(x -> x.isPublished() && x.getStatus() != Enums.RecruitmentStatus.DRAFT)
            .orElseThrow(() -> new NotFoundException("Post not found"));
        @SuppressWarnings("unchecked")
        Set<Long> viewed = (Set<Long>) session.getAttribute("viewed");
        if (viewed == null) { viewed = new HashSet<>(); session.setAttribute("viewed", viewed); }
        if (viewed.add(r.getId())) svc.incrementHits(r.getId());
        m.addAttribute("r", r);
        m.addAttribute("views", tracking.views(r));
        m.addAttribute("status", tracking.currentStatus(r));
        m.addAttribute("category", svc.category(r));
        m.addAttribute("sections", r.getSections().stream().filter(s -> s.isVisible() && s.getBodyHtml() != null && !s.getBodyHtml().isBlank()).toList());
        m.addAttribute("done", r.getPhases().stream().filter(p -> p.getStatus() == Enums.PhaseStatus.COMPLETED && p.getActualDate() != null)
            .sorted((a, b) -> b.getActualDate().compareTo(a.getActualDate())).limit(6).toList());
        m.addAttribute("dateChanges", changes.findByPhaseRecruitmentIdOrderByChangedAtDesc(r.getId()).stream().limit(5).toList());
        m.addAttribute("comments", comments.findByRecruitmentIdAndStatusOrderByCreatedAtDesc(r.getId(), Enums.CommentStatus.APPROVED));
        m.addAttribute("related", svc.publicList().stream().filter(x -> !x.getId().equals(r.getId())
            && (x.getOrganization().getId().equals(r.getOrganization().getId()) || svc.category(x) == svc.category(r))).limit(5).toList());
        m.addAttribute("trending", svc.trending(6));
        m.addAttribute("comment", new Comment());
        return "public/post";
    }

    @PostMapping("/job/{slug}/comment")
    public String comment(@PathVariable String slug, @Valid @ModelAttribute("comment") Comment f, BindingResult br,
                          @RequestParam(defaultValue = "") String website, RedirectAttributes ra) {
        Recruitment r = recs.findBySlug(slug).filter(Recruitment::isPublished).orElseThrow(() -> new NotFoundException("Post not found"));
        if (!website.isBlank()) return "redirect:/job/" + slug;               // honeypot: bots fill hidden fields
        if (br.hasErrors()) {
            ra.addFlashAttribute("error", "Please enter your name (2 to 40 characters) and a comment (3 to 500 characters).");
        } else {
            Comment c = new Comment();
            c.setRecruitment(r);
            c.setName(Texts.cut(f.getName().trim(), 40));
            c.setText(Texts.cut(f.getText().trim(), 500));
            comments.save(c);
            ra.addFlashAttribute("msg", "Thanks! Your comment will appear after review.");
        }
        return "redirect:/job/" + slug + "#comments";
    }

    // ---------- contact and info pages ----------
    @GetMapping("/contact")
    public String contactForm(Model m) {
        m.addAttribute("contact", new ContactMessage());
        return "public/contact";
    }

    @PostMapping("/contact")
    public String contact(@Valid @ModelAttribute("contact") ContactMessage f, BindingResult br, @RequestParam(defaultValue = "") String website,
                          RedirectAttributes ra) {
        if (!website.isBlank()) return "redirect:/contact";
        if (br.hasErrors()) return "public/contact";
        ContactMessage c = new ContactMessage();
        c.setName(f.getName().trim()); c.setEmail(f.getEmail().trim()); c.setSubject(f.getSubject()); c.setMessage(f.getMessage().trim());
        messages.save(c);
        ra.addFlashAttribute("msg", "Message sent. We will reply by email.");
        return "redirect:/contact";
    }

    @GetMapping({"/about", "/privacy", "/terms"})
    public String info(jakarta.servlet.http.HttpServletRequest req, Model m) {
        String p = req.getRequestURI();
        m.addAttribute("title", p.equals("/about") ? "About us" : p.equals("/privacy") ? "Privacy policy" : "Terms and disclaimer");
        m.addAttribute("page", p.substring(1));
        return "public/page";
    }
}
