package com.sarkarihub.repo;

import com.sarkarihub.domain.*;
import java.util.*;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CommentRepository extends JpaRepository<Comment, Long> {
    List<Comment> findByRecruitmentIdAndStatusOrderByCreatedAtDesc(Long recruitmentId, Enums.CommentStatus status);
    List<Comment> findTop100ByOrderByCreatedAtDesc();
    long countByStatus(Enums.CommentStatus status);
    void deleteByRecruitmentId(Long recruitmentId);
}
