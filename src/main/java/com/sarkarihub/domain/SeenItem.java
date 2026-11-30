package com.sarkarihub.domain;

import jakarta.persistence.*;
import java.time.Instant;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Memory of everything already handled. A fingerprint stored here is never alerted again. */
@Entity @Getter @Setter @NoArgsConstructor
public class SeenItem {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(nullable = false, unique = true, length = 80) private String fingerprint;
    @Column(length = 300) private String title;
    private Long organizationId;
    @Column(length = 200) private String reason;
    private String contentHash;
    private Instant firstSeenAt = Instant.now();
}
