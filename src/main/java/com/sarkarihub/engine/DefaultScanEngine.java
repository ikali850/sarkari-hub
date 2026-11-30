package com.sarkarihub.engine;

import com.sarkarihub.domain.Phase;
import com.sarkarihub.repo.PhaseRepository;
import org.springframework.stereotype.Service;

@Service
public class DefaultScanEngine implements ScanEngine {
    private final OrganizationScanService orgScan;
    private final PhaseTrackerService tracker;
    private final PhaseRepository phases;

    public DefaultScanEngine(OrganizationScanService orgScan, PhaseTrackerService tracker, PhaseRepository phases) {
        this.orgScan = orgScan; this.tracker = tracker; this.phases = phases;
    }

    @Override public String scanOrganization(Long id, boolean force) { return orgScan.scan(id, force).text(); }
    @Override public String scanAllDue(boolean force) { return orgScan.runDue(force); }

    @Override
    public String trackPhase(Long phaseId) {
        Phase p = phases.findById(phaseId).orElseThrow();
        return tracker.check(p).message();
    }

    @Override public String trackAllDue(boolean force) { return tracker.runDue(force); }
}
