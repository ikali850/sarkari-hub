package com.sarkarihub.domain;

import jakarta.persistence.*;
import java.time.Instant;
import java.time.LocalDate;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity @Getter @Setter @NoArgsConstructor
public class PhaseDateChange {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) private Phase phase;
    private LocalDate oldDate;
    private LocalDate newDate;
    @Column(length = 300) private String reason;
    private String changedBy;
    private Instant changedAt = Instant.now();
}
