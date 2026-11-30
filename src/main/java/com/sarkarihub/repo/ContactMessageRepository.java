package com.sarkarihub.repo;

import com.sarkarihub.domain.*;
import java.util.*;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ContactMessageRepository extends JpaRepository<ContactMessage, Long> {
    List<ContactMessage> findTop100ByOrderByCreatedAtDesc();
    long countByStatus(Enums.MessageStatus status);
}
