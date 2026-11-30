package com.sarkarihub.engine;

import static org.junit.jupiter.api.Assertions.*;

import com.sarkarihub.domain.Enums;
import com.sarkarihub.domain.Phase;
import com.sarkarihub.domain.Recruitment;
import com.sarkarihub.service.TrackingService;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class TrackingRulesTest {
    private Phase phase(String name, Enums.PhaseStatus st, int days, boolean awaited) {
        Phase p = new Phase();
        p.setName(name); p.setStatus(st); p.setExpectedDate(LocalDate.now().plusDays(days)); p.setAwaitedRelease(awaited);
        return p;
    }

    @Test void dateBasedPhaseEndsOnItsDate() {
        assertTrue(TrackingService.ended(phase("Application", Enums.PhaseStatus.IN_PROGRESS, -1, false), LocalDate.now()));
        assertFalse(TrackingService.ended(phase("Application", Enums.PhaseStatus.IN_PROGRESS, 3, false), LocalDate.now()));
    }

    @Test void awaitedReleaseDoesNotEndByDate() {
        assertFalse(TrackingService.ended(phase("Admit Card", Enums.PhaseStatus.NOT_STARTED, -5, true), LocalDate.now()));
        assertTrue(TrackingService.ended(phase("Admit Card", Enums.PhaseStatus.COMPLETED, -5, true), LocalDate.now()));
    }

    @Test void trackerMatchesByAdvertisementNumberOrTitleWords() {
        Recruitment r = new Recruitment();
        r.setTitle("UP Police Constable Recruitment 2026");
        r.setAdvertisementNo("PRPB-2026/01");
        assertTrue(PhaseTrackerService.matches(r, "Admit card for advertisement PRPB-2026/01"));
        assertTrue(PhaseTrackerService.matches(r, "UP Police Constable admit card released"));
        assertFalse(PhaseTrackerService.matches(r, "SSC CGL admit card"));
    }

    @Test void classifierFindsAdvertisementNumber() {
        assertEquals("PRPB-2026/01", NoticeClassifier.findAdv("Advertisement No: PRPB-2026/01 for Constable"));
    }
}
