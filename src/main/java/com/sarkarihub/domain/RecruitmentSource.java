package com.sarkarihub.domain;

import jakarta.persistence.*;
import jakarta.validation.constraints.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** An official source saved while writing a recruitment. The tracker reads these to find updates. */
@Entity @Getter @Setter @NoArgsConstructor
public class RecruitmentSource {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) private Recruitment recruitment;
    @NotBlank @Size(max = 80) private String label;
    @NotBlank @Size(max = 500) @Pattern(regexp = "^https?://.+", message = "Must start with http:// or https://") private String url;
}
