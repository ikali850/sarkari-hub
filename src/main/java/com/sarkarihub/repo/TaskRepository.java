package com.sarkarihub.repo;

import com.sarkarihub.domain.*;
import java.time.LocalDate;
import java.util.*;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TaskRepository extends JpaRepository<Task, Long> {
    List<Task> findByStatusNotOrderByDueDateAsc(Enums.TaskStatus status);
    List<Task> findByAutoKeyAndStatusNot(String autoKey, Enums.TaskStatus status);
    List<Task> findByAutoKeyStartingWithAndStatusNot(String prefix, Enums.TaskStatus status);
    long countByAssigneeIdAndStatusNot(Long assigneeId, Enums.TaskStatus status);
    List<Task> findByDueDateBetweenAndStatusNot(LocalDate from, LocalDate to, Enums.TaskStatus status);
    List<Task> findByAssigneeIdAndStatusNotOrderByDueDateAsc(Long assigneeId, Enums.TaskStatus status);
    void deleteByRecruitmentId(Long recruitmentId);
    void deleteByPhaseId(Long phaseId);
}
