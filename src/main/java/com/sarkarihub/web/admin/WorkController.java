package com.sarkarihub.web.admin;

import com.sarkarihub.config.NotFoundException;
import com.sarkarihub.domain.*;
import com.sarkarihub.repo.*;
import com.sarkarihub.service.*;
import jakarta.validation.Valid;
import java.security.Principal;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** Tasks, users, and the inbox (comments and contact messages). */
@Controller
@RequestMapping("/admin")
public class WorkController {
    private final TaskRepository tasks;
    private final AppUserRepository users;
    private final RecruitmentRepository recs;
    private final CommentRepository comments;
    private final ContactMessageRepository messages;
    private final PasswordEncoder encoder;
    private final CurrentUser current;

    public WorkController(TaskRepository tasks, AppUserRepository users, RecruitmentRepository recs, CommentRepository comments,
                          ContactMessageRepository messages, PasswordEncoder encoder, CurrentUser current) {
        this.tasks = tasks; this.users = users; this.recs = recs; this.comments = comments; this.messages = messages;
        this.encoder = encoder; this.current = current;
    }

    @InitBinder("task")
    void taskBinder(WebDataBinder b) { b.setAllowedFields("title", "type", "priority", "dueDate", "note"); }

    // ---------- tasks ----------
    @GetMapping("/tasks")
    public String tasks(Model m) {
        m.addAttribute("open", tasks.findByStatusNotOrderByDueDateAsc(Enums.TaskStatus.DONE));
        m.addAttribute("users", users.findByEnabledTrueOrderByName());
        m.addAttribute("recs", recs.findAll());
        m.addAttribute("priorities", Enums.Priority.values());
        m.addAttribute("statuses", Enums.TaskStatus.values());
        return "admin/tasks";
    }

    @PostMapping("/tasks")
    public String addTask(@Valid @ModelAttribute("task") Task f, BindingResult br, @RequestParam(required = false) Long recruitmentId,
                          @RequestParam(required = false) Long assigneeId, RedirectAttributes ra) {
        if (br.hasErrors()) { AdminSupport.flashErrors(ra, br); return "redirect:/admin/tasks"; }
        f.setId(null);
        f.setRecruitment(recruitmentId == null ? null : recs.findById(recruitmentId).orElse(null));
        f.setAssignee(assigneeId == null ? null : users.findById(assigneeId).orElse(null));
        tasks.save(f);
        ra.addFlashAttribute("msg", "Task created.");
        return "redirect:/admin/tasks";
    }

    @PostMapping("/tasks/{id}/status")
    public String taskStatus(@PathVariable Long id, @RequestParam Enums.TaskStatus status, RedirectAttributes ra) {
        Task t = tasks.findById(id).orElseThrow(() -> new NotFoundException("Task"));
        t.setStatus(status);
        tasks.save(t);
        return "redirect:/admin/tasks";
    }

    @PostMapping("/tasks/{id}/assign")
    public String assign(@PathVariable Long id, @RequestParam Long assigneeId) {
        Task t = tasks.findById(id).orElseThrow(() -> new NotFoundException("Task"));
        t.setAssignee(users.findById(assigneeId).orElse(null));
        tasks.save(t);
        return "redirect:/admin/tasks";
    }

    // ---------- users (ADMIN only by URL rule) ----------
    static boolean strong(String p) { return p != null && p.length() >= 10 && p.matches(".*[A-Za-z].*") && p.matches(".*\\d.*"); }

    @GetMapping("/users")
    public String users(Model m) {
        m.addAttribute("users", users.findAll());
        m.addAttribute("roles", Enums.Role.values());
        return "admin/users";
    }

    @PostMapping("/users")
    public String addUser(@RequestParam String name, @RequestParam String email, @RequestParam Enums.Role role, @RequestParam String password, RedirectAttributes ra) {
        String e = email == null ? "" : email.trim().toLowerCase();
        if (name == null || name.trim().length() < 2 || name.length() > 80 || !e.matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$") || e.length() > 120) {
            ra.addFlashAttribute("error", "Enter a name and a valid email.");
        } else if (!strong(password)) {
            ra.addFlashAttribute("error", "Password needs at least 10 characters with letters and digits.");
        } else if (users.existsByEmailIgnoreCase(e)) {
            ra.addFlashAttribute("error", "That email already exists.");
        } else {
            AppUser u = new AppUser();
            u.setName(name.trim()); u.setEmail(e); u.setRole(role); u.setPasswordHash(encoder.encode(password));
            users.save(u);
            ra.addFlashAttribute("msg", "User created.");
        }
        return "redirect:/admin/users";
    }

    @PostMapping("/users/{id}/toggle")
    public String toggle(@PathVariable Long id, Principal p, RedirectAttributes ra) {
        AppUser me = current.get(p), u = users.findById(id).orElseThrow(() -> new NotFoundException("User"));
        if (u.getId().equals(me.getId())) { ra.addFlashAttribute("error", "You cannot disable yourself."); return "redirect:/admin/users"; }
        if (u.isEnabled() && u.getRole() == Enums.Role.ADMIN && users.countByRoleAndEnabledTrue(Enums.Role.ADMIN) < 2) {
            ra.addFlashAttribute("error", "At least one active admin is required."); return "redirect:/admin/users";
        }
        u.setEnabled(!u.isEnabled());
        users.save(u);
        ra.addFlashAttribute("msg", u.isEnabled() ? "User enabled." : "User disabled.");
        return "redirect:/admin/users";
    }

    @PostMapping("/users/{id}/role")
    public String role(@PathVariable Long id, @RequestParam Enums.Role role, Principal p, RedirectAttributes ra) {
        AppUser me = current.get(p), u = users.findById(id).orElseThrow(() -> new NotFoundException("User"));
        if (u.getId().equals(me.getId())) { ra.addFlashAttribute("error", "You cannot change your own role."); return "redirect:/admin/users"; }
        u.setRole(role);
        users.save(u);
        ra.addFlashAttribute("msg", "Role updated.");
        return "redirect:/admin/users";
    }

    @PostMapping("/users/{id}/password")
    public String password(@PathVariable Long id, @RequestParam String password, RedirectAttributes ra) {
        if (!strong(password)) { ra.addFlashAttribute("error", "Password needs at least 10 characters with letters and digits."); return "redirect:/admin/users"; }
        AppUser u = users.findById(id).orElseThrow(() -> new NotFoundException("User"));
        u.setPasswordHash(encoder.encode(password));
        u.setFailedAttempts(0); u.setLockedUntil(null);
        users.save(u);
        ra.addFlashAttribute("msg", "Password updated.");
        return "redirect:/admin/users";
    }

    @PostMapping("/users/{id}/delete")
    public String deleteUser(@PathVariable Long id, Principal p, RedirectAttributes ra) {
        AppUser me = current.get(p), u = users.findById(id).orElseThrow(() -> new NotFoundException("User"));
        if (u.getId().equals(me.getId())) { ra.addFlashAttribute("error", "You cannot delete yourself."); return "redirect:/admin/users"; }
        if (u.getRole() == Enums.Role.ADMIN && users.countByRoleAndEnabledTrue(Enums.Role.ADMIN) < 2 && u.isEnabled()) {
            ra.addFlashAttribute("error", "At least one active admin is required."); return "redirect:/admin/users";
        }
        for (Task t : tasks.findAll()) if (t.getAssignee() != null && t.getAssignee().getId().equals(id)) { t.setAssignee(me); tasks.save(t); }
        for (Recruitment r : recs.findAll()) if (r.getAssignedEditor() != null && r.getAssignedEditor().getId().equals(id)) { r.setAssignedEditor(me); recs.save(r); }
        users.delete(u);
        ra.addFlashAttribute("msg", "User deleted. Open work was reassigned to you.");
        return "redirect:/admin/users";
    }

    // ---------- inbox ----------
    @GetMapping("/inbox")
    public String inbox(Model m) {
        m.addAttribute("comments", comments.findTop100ByOrderByCreatedAtDesc());
        m.addAttribute("messages", messages.findTop100ByOrderByCreatedAtDesc());
        return "admin/inbox";
    }

    @PostMapping("/inbox/comments/{id}")
    public String commentAction(@PathVariable Long id, @RequestParam Enums.CommentStatus status, @RequestParam(required = false) String reply, RedirectAttributes ra) {
        Comment c = comments.findById(id).orElseThrow(() -> new NotFoundException("Comment"));
        c.setStatus(status);
        c.setAdminReply(reply == null || reply.isBlank() ? null : Texts.cut(reply.trim(), 500));
        comments.save(c);
        ra.addFlashAttribute("msg", "Comment updated.");
        return "redirect:/admin/inbox";
    }

    @PostMapping("/inbox/comments/{id}/delete")
    public String commentDelete(@PathVariable Long id) { comments.deleteById(id); return "redirect:/admin/inbox"; }

    @PostMapping("/inbox/messages/{id}")
    public String messageStatus(@PathVariable Long id, @RequestParam Enums.MessageStatus status) {
        ContactMessage c = messages.findById(id).orElseThrow(() -> new NotFoundException("Message"));
        c.setStatus(status);
        messages.save(c);
        return "redirect:/admin/inbox";
    }

    @PostMapping("/inbox/messages/{id}/delete")
    public String messageDelete(@PathVariable Long id) { messages.deleteById(id); return "redirect:/admin/inbox"; }
}
