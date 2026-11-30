package com.sarkarihub.domain;

import jakarta.persistence.*;
import jakarta.validation.constraints.*;
import java.time.Instant;
import java.time.LocalDate;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.format.annotation.DateTimeFormat;

/**
 * One phase of a recruitment, from notification to final result.
 * groupName is empty for phases common to all posts, or a post name (for example "Constable").
 */
@Entity @Getter @Setter @NoArgsConstructor
public class Phase {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) private Recruitment recruitment;
    @Size(max = 60) @Column(nullable = false) private String groupName = "";
    @NotBlank @Size(max = 80) private String name;
    private int sortOrder;
    @Enumerated(EnumType.STRING) @Column(nullable = false) private Enums.PhaseStatus status = Enums.PhaseStatus.NOT_STARTED;
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) private LocalDate startDate;
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) private LocalDate expectedDate;
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) private LocalDate actualDate;
    /** true = ends only when officially released (admit card, result). false = ends by its date (application, exam). */
    private boolean awaitedRelease;
    @Enumerated(EnumType.STRING) @Column(nullable = false) private Enums.TrackMode mode = Enums.TrackMode.AUTO;
    @Size(max = 500) @Pattern(regexp = "^$|^https?://.+", message = "Must start with http:// or https://") private String sourceUrl;
    private Instant lastCheckAt;
    @Column(length = 300) private String lastCheckResult;
}
