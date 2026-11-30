package com.sarkarihub.domain;

import jakarta.persistence.*;
import java.time.Instant;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Something the engine found that an admin or editor must review. The engine never publishes anything. */
@Entity @Getter @Setter @NoArgsConstructor
public class Alert {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Enumerated(EnumType.STRING) @Column(nullable = false) private Enums.AlertKind kind;
    @Enumerated(EnumType.STRING) @Column(nullable = false) private Enums.AlertStatus status = Enums.AlertStatus.NEW;
    @ManyToOne(fetch = FetchType.LAZY) private Organization organization;
    @ManyToOne(fetch = FetchType.LAZY) private Recruitment recruitment;
    @ManyToOne(fetch = FetchType.LAZY) private Phase phase;
    @Column(length = 300) private String title;
    private String advertisementNo;
    @Column(length = 600) private String url;
    @Column(length = 1000) private String evidence;
    private int confidence;
    @Enumerated(EnumType.STRING) private Enums.Priority priority = Enums.Priority.MEDIUM;
    @Column(length = 80) private String fingerprint;
    private Instant createdAt = Instant.now();
    private Instant resolvedAt;
    private String resolvedBy;
    @Column(length = 200) private String resolution;
}
