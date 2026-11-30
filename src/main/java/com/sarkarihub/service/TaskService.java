package com.sarkarihub.service;

import com.sarkarihub.domain.*;
import com.sarkarihub.repo.*;
import java.time.LocalDate;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Creates and closes tracking tasks automatically, and picks who gets them. */
@Service
public class TaskService {
    private final TaskRepository tasks;
    private final AppUserRepository users;
    private final TrackingService tracking;

    public TaskService(TaskRepository tasks, AppUserRepository users, TrackingService tracking) {
        this.tasks = tasks; this.users = users; this.tracking = tracking;
    }

    /** The recruitment's editor, or the active user with the fewest open tasks. */
    public AppUser assigneeFor(Recruitment r) {
        if (r.getAssignedEditor() != null && r.getAssignedEditor().isEnabled()) return r.getAssignedEditor();
        return users.findByEnabledTrueOrderByName().stream()
            .min(Comparator.comparingLong(u -> tasks.countByAssigneeIdAndStatusNot(u.getId(), Enums.TaskStatus.DONE)))
            .orElse(null);
    }

    /** One open task per watched phase. Tasks close themselves when the phase is no longer watched. */
    @Transactional
    public void sync() {
        Set<String> keys = new HashSet<>();
        for (TrackingService.WatchItem w : tracking.watchList()) {
            String key = "phase:" + w.p().getId();
            keys.add(key);
            if (!tasks.findByAutoKeyAndStatusNot(key, Enums.TaskStatus.DONE).isEmpty()) continue;
            Task t = new Task();
            t.setTitle(Texts.cut("Track: " + w.r().getTitle() + (w.group().isBlank() ? "" : " (" + w.group() + ")") + " / " + w.p().getName(), 220));
            t.setType("Stage tracking");
            t.setRecruitment(w.r()); t.setPhase(w.p());
            t.setAssignee(assigneeFor(w.r()));
            t.setPriority(w.level());
            t.setDueDate(w.p().getExpectedDate() != null ? w.p().getExpectedDate() : LocalDate.now().plusDays(3));
            t.setNote(w.manual() ? "Manual tracking: check the source yourself." : "The engine watches this. Check it if flagged.");
            t.setAutoKey(key);
            tasks.save(t);
        }
        for (Task t : tasks.findByAutoKeyStartingWithAndStatusNot("phase:", Enums.TaskStatus.DONE))
            if (!keys.contains(t.getAutoKey())) { t.setStatus(Enums.TaskStatus.DONE); tasks.save(t); }
        LocalDate today = LocalDate.now();
        for (Task t : tasks.findByAutoKeyStartingWithAndStatusNot("manual:", Enums.TaskStatus.DONE))
            if (t.getPhase() == null || TrackingService.ended(t.getPhase(), today)) { t.setStatus(Enums.TaskStatus.DONE); tasks.save(t); }
    }

    /** Asks a person to check by hand, because the engine could not find the release. */
    @Transactional
    public void ensureManual(Phase p, String note) {
        String key = "manual:" + p.getId();
        if (!tasks.findByAutoKeyAndStatusNot(key, Enums.TaskStatus.DONE).isEmpty()) return;
        Recruitment r = p.getRecruitment();
        Task t = new Task();
        t.setTitle(Texts.cut("Check manually: " + r.getTitle() + " / " + p.getName(), 220));
        t.setType("Manual check");
        t.setRecruitment(r); t.setPhase(p); t.setAssignee(assigneeFor(r));
        t.setPriority(Enums.Priority.HIGH);
        t.setDueDate(LocalDate.now());
        t.setNote(Texts.cut(note, 500));
        t.setAutoKey(key);
        tasks.save(t);
    }
}
