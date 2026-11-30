package com.sarkarihub.repo;

import com.sarkarihub.domain.*;
import java.util.*;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AlertRepository extends JpaRepository<Alert, Long> {
    List<Alert> findByStatusOrderByCreatedAtDesc(Enums.AlertStatus status);
    List<Alert> findTop50ByStatusNotOrderByCreatedAtDesc(Enums.AlertStatus status);
    long countByStatus(Enums.AlertStatus status);
    boolean existsByFingerprintAndStatus(String fingerprint, Enums.AlertStatus status);
    void deleteByRecruitmentId(Long recruitmentId);
    void deleteByPhaseId(Long phaseId);
}
