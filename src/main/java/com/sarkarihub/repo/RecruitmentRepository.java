package com.sarkarihub.repo;

import com.sarkarihub.domain.*;
import java.util.*;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

public interface RecruitmentRepository extends JpaRepository<Recruitment, Long>, JpaSpecificationExecutor<Recruitment> {
    Optional<Recruitment> findBySlug(String slug);
    boolean existsBySlug(String slug);
    List<Recruitment> findByOrganizationIdOrderByUpdatedAtDesc(Long orgId);
    List<Recruitment> findByStatus(Enums.RecruitmentStatus status);
    List<Recruitment> findByPublishedTrueAndStatusIn(Collection<Enums.RecruitmentStatus> statuses);
    List<Recruitment> findByOrganizationId(Long orgId);
    Optional<Recruitment> findFirstByOrganizationIdAndAdvertisementNoIgnoreCase(Long orgId, String advertisementNo);
    long countByStatus(Enums.RecruitmentStatus status);

    @Modifying @Transactional
    @Query("update Recruitment r set r.hits = r.hits + 1 where r.id = :id")
    void incrementHits(@Param("id") Long id);
}
