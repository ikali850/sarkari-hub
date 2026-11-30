package com.sarkarihub.repo;

import com.sarkarihub.domain.*;
import java.util.*;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SeenItemRepository extends JpaRepository<SeenItem, Long> {
    Optional<SeenItem> findByFingerprint(String fingerprint);
    boolean existsByFingerprint(String fingerprint);
    List<SeenItem> findTop300ByOrderByFirstSeenAtDesc();
}
