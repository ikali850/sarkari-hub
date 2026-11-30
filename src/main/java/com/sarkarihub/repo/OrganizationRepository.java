package com.sarkarihub.repo;

import com.sarkarihub.domain.*;
import java.util.*;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OrganizationRepository extends JpaRepository<Organization, Long> {
    Optional<Organization> findBySlug(String slug);
    Optional<Organization> findByShortNameIgnoreCase(String shortName);
    boolean existsBySlug(String slug);
    List<Organization> findAllByOrderByNameAsc();
    List<Organization> findByMonitoringEnabledTrue();
}
