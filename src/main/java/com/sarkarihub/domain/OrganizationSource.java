package com.sarkarihub.domain;

import jakarta.persistence.*;
import jakarta.validation.constraints.*;
import java.time.Instant;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** One URL of an organization that the scanner reads (notice page, recruitment page, results page...). */
@Entity @Getter @Setter @NoArgsConstructor
public class OrganizationSource {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) private Organization organization;
    @NotBlank @Size(max = 80) private String label;
    @NotBlank @Size(max = 500) @Pattern(regexp = "^https?://.+", message = "Must start with http:// or https://") private String url;
    @Enumerated(EnumType.STRING) @Column(nullable = false) private Enums.SourceType type = Enums.SourceType.NOTICE;
    /** CSS selector for the links to read. Default reads every link. Change it per site to improve results. */
    @Size(max = 200) private String itemSelector = "a[href]";
    /** Which adapter reads this source. GENERIC_HTML is built in; add your own adapters later. */
    @Size(max = 40) private String adapterType = "GENERIC_HTML";
    private boolean enabled = true;
    private String lastHash;
    private Instant lastScanAt;
    private String lastStatus;
    private int failCount;
    @Column(length = 400) private String lastError;
}
