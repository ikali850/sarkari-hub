package com.sarkarihub.domain;

import jakarta.persistence.*;
import jakarta.validation.constraints.*;
import java.time.Instant;
import java.time.LocalDate;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.format.annotation.DateTimeFormat;

@Entity @Getter @Setter @NoArgsConstructor
public class Task {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @NotBlank @Size(max = 220) private String title;
    @Size(max = 60) private String type;
    @ManyToOne(fetch = FetchType.LAZY) private Recruitment recruitment;
    @ManyToOne(fetch = FetchType.LAZY) private Phase phase;
    @ManyToOne(fetch = FetchType.LAZY) private AppUser assignee;
    @Enumerated(EnumType.STRING) @Column(nullable = false) private Enums.Priority priority = Enums.Priority.MEDIUM;
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) private LocalDate dueDate;
    @Enumerated(EnumType.STRING) @Column(nullable = false) private Enums.TaskStatus status = Enums.TaskStatus.TODO;
    @Size(max = 500) private String note;
    /** Set for tasks created by the system, for example "phase:12". Prevents duplicates. */
    @Column(length = 60) private String autoKey;
    private Instant createdAt = Instant.now();
}
