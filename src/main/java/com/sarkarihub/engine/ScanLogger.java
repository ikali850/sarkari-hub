package com.sarkarihub.engine;

import com.sarkarihub.domain.ScanLog;
import com.sarkarihub.repo.ScanLogRepository;
import com.sarkarihub.service.Texts;
import org.springframework.stereotype.Component;

@Component
public class ScanLogger {
    private final ScanLogRepository repo;

    public ScanLogger(ScanLogRepository repo) { this.repo = repo; }

    public void log(String kind, Long orgId, Long recId, Long phaseId, String subject, boolean ok, int found, int created, String msg) {
        ScanLog l = new ScanLog();
        l.setKind(kind); l.setOrganizationId(orgId); l.setRecruitmentId(recId); l.setPhaseId(phaseId);
        l.setSubject(Texts.cut(subject, 300)); l.setOk(ok); l.setFound(found); l.setCreated(created); l.setMessage(Texts.cut(msg, 400));
        repo.save(l);
    }
}
