package com.sarkarihub.repo;

import com.sarkarihub.domain.*;
import java.util.*;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ScanLogRepository extends JpaRepository<ScanLog, Long> {
    List<ScanLog> findTop200ByOrderByAtDesc();
    List<ScanLog> findTop50ByKindOrderByAtDesc(String kind);
    void deleteByRecruitmentId(Long recruitmentId);
}
