package com.sarkarihub.repo;

import com.sarkarihub.domain.*;
import java.util.*;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PhaseDateChangeRepository extends JpaRepository<PhaseDateChange, Long> {
    List<PhaseDateChange> findByPhaseRecruitmentIdOrderByChangedAtDesc(Long recruitmentId);
    void deleteByPhaseId(Long phaseId);
}
