package com.sarkarihub.domain;

import jakarta.persistence.*;
import java.time.Instant;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** One line per scan, so the admin can see what was found and what was not. */
@Entity @Getter @Setter @NoArgsConstructor
public class ScanLog {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(length = 20) private String kind;          // DISCOVER or TRACK
    private Long organizationId;
    private Long recruitmentId;
    private Long phaseId;
    @Column(length = 300) private String subject;
    private boolean ok;
    private int found;
    private int created;
    @Column(length = 400) private String message;
    private Instant at = Instant.now();
}
