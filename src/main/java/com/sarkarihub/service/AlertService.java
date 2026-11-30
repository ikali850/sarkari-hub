package com.sarkarihub.service;

import com.sarkarihub.config.NotFoundException;
import com.sarkarihub.domain.*;
import com.sarkarihub.repo.*;
import java.time.Instant;
import java.time.LocalDate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Creates alerts for the engine and handles what an admin does with them. */
@Service
public class AlertService {
    private final AlertRepository alerts;
    private final SeenItemRepository seen;
    private final PhaseRepository phases;
    private final RecruitmentRepository recs;
    private final OrganizationRepository orgs;
    private final TaskRepository tasks;
    private final RecruitmentService recruitments;
    private final TaskService taskService;

    public AlertService(AlertRepository alerts, SeenItemRepository seen, PhaseRepository phases, RecruitmentRepository recs,
                        OrganizationRepository orgs, TaskRepository tasks, RecruitmentService recruitments, TaskService taskService) {
        this.alerts = alerts; this.seen = seen; this.phases = phases; this.recs = recs; this.orgs = orgs;
        this.tasks = tasks; this.recruitments = recruitments; this.taskService = taskService;
    }

    @Transactional
    public Alert raise(Enums.AlertKind kind, Organization o, Recruitment r, Phase p, String title, String adv, String url,
                       String evidence, int confidence, Enums.Priority priority, String fingerprint) {
        if (fingerprint != null && alerts.existsByFingerprintAndStatus(fingerprint, Enums.AlertStatus.NEW)) return null;
        Alert a = new Alert();
        a.setKind(kind); a.setOrganization(o); a.setRecruitment(r); a.setPhase(p);
        a.setTitle(Texts.cut(title, 300)); a.setAdvertisementNo(Texts.cut(adv, 60)); a.setUrl(Texts.cut(url, 600));
        a.setEvidence(Texts.cut(evidence, 1000)); a.setConfidence(confidence); a.setPriority(priority); a.setFingerprint(fingerprint);
        return alerts.save(a);
    }

    private void resolve(Alert a, Enums.AlertStatus st, String by, String resolution) {
        a.setStatus(st); a.setResolvedAt(Instant.now()); a.setResolvedBy(by); a.setResolution(Texts.cut(resolution, 200));
        alerts.save(a);
        if (a.getFingerprint() != null)
            seen.findByFingerprint(a.getFingerprint()).ifPresent(s -> { s.setReason(Texts.cut(resolution, 200)); seen.save(s); });
    }

    /** New notice becomes a draft recruitment with default phases, assigned to the person who accepted it. */
    @Transactional
    public Recruitment acceptNew(Long alertId, AppUser by) {
        Alert a = get(alertId);
        Organization o = a.getOrganization();
        Recruitment f = new Recruitment();
        f.setTitle(Texts.cut(a.getTitle() == null ? "New recruitment" : a.getTitle(), 200));
        f.setAdvertisementNo(a.getAdvertisementNo());
        f.setYear(LocalDate.now().getYear());
        Recruitment r = recruitments.create(f, o.getId(), by.getId(), "std");
        if (a.getUrl() != null) {
            RecruitmentSource s = new RecruitmentSource();
            s.setLabel("Detected notice"); s.setUrl(a.getUrl());
            recruitments.addSource(r, s);
        }
        Task t = new Task();
        t.setTitle("Verify and write: " + Texts.cut(r.getTitle(), 150)); t.setType("New recruitment");
        t.setRecruitment(r); t.setAssignee(by); t.setPriority(Enums.Priority.HIGH);
        t.setDueDate(LocalDate.now().plusDays(2)); t.setNote("Created from an organization scan. Check the notice, fill details and phases.");
        tasks.save(t);
        resolve(a, Enums.AlertStatus.ACCEPTED, by.getName(), "PROCESSED: recruitment created");
        return r;
    }

    @Transactional
    public void addToExisting(Long alertId, Long recruitmentId, AppUser by) {
        Alert a = get(alertId);
        Recruitment r = recruitments.get(recruitmentId);
        Task t = new Task();
        t.setTitle("Verify update: " + Texts.cut(a.getTitle(), 170)); t.setType("Update verification");
        t.setRecruitment(r); t.setAssignee(r.getAssignedEditor() != null ? r.getAssignedEditor() : by);
        t.setPriority(Enums.Priority.CRITICAL); t.setDueDate(LocalDate.now());
        t.setNote("Open the source, confirm the change, then edit the phase dates. " + (a.getUrl() == null ? "" : a.getUrl()));
        tasks.save(t);
        resolve(a, Enums.AlertStatus.ACCEPTED, by.getName(), "PROCESSED: added to " + Texts.cut(r.getTitle(), 120));
    }

    /** The tracker found the release of a phase. Accepting marks the phase completed. */
    @Transactional
    public void acceptPhase(Long alertId, AppUser by) {
        Alert a = get(alertId);
        Phase p = a.getPhase();
        if (p != null) {
            p.setStatus(Enums.PhaseStatus.COMPLETED); p.setActualDate(LocalDate.now());
            p.setLastCheckAt(Instant.now()); p.setLastCheckResult("Released: confirmed by " + by.getName());
            phases.save(p);
            Recruitment r = p.getRecruitment();
            r.setUpdatedAt(Instant.now());
            recs.save(r);
        }
        resolve(a, Enums.AlertStatus.ACCEPTED, by.getName(), "PROCESSED: phase marked released");
        taskService.sync();
    }

    @Transactional
    public void ignore(Long alertId, String reason, AppUser by) {
        resolve(get(alertId), Enums.AlertStatus.IGNORED, by.getName(), "IGNORED: " + (reason == null || reason.isBlank() ? "Not useful" : reason));
    }

    /** Lets a remembered notice appear in a future scan again. */
    @Transactional
    public void restore(Long seenId) { seen.deleteById(seenId); }

    public Alert get(Long id) { return alerts.findById(id).orElseThrow(() -> new NotFoundException("Alert not found")); }
}
