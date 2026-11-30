package com.sarkarihub.domain;

import jakarta.persistence.*;
import jakarta.validation.constraints.*;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity @Getter @Setter @NoArgsConstructor
public class Recruitment {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @NotBlank @Size(max = 200) private String title;
    @Column(unique = true) private String slug;
    @Size(max = 60) private String advertisementNo;
    @Min(2000) @Max(2100) @Column(name = "recruit_year") private int year = java.time.Year.now().getValue();
    @ManyToOne(fetch = FetchType.LAZY, optional = false) private Organization organization;
    @Min(0) @Max(10000000) private int vacancies;
    @Enumerated(EnumType.STRING) @Column(nullable = false) private Enums.RecruitmentStatus status = Enums.RecruitmentStatus.DRAFT;
    private boolean published;
    /** When set, this category is shown instead of the automatic one (derived from the current phase). */
    @Enumerated(EnumType.STRING) private Enums.PostCategory manualCategory;
    @Size(max = 400) private String summary;
    @ManyToOne(fetch = FetchType.LAZY) private AppUser assignedEditor;
    @Min(1) @Max(50) private Integer trendingRank;
    private long hits;
    @Enumerated(EnumType.STRING) private Enums.Priority priorityOverride;
    private Instant createdAt = Instant.now();
    private Instant updatedAt = Instant.now();
    private Instant completedAt;

    @OneToMany(mappedBy = "recruitment", cascade = CascadeType.ALL, orphanRemoval = true) @OrderBy("sortOrder, id")
    private List<Phase> phases = new ArrayList<>();
    @OneToMany(mappedBy = "recruitment", cascade = CascadeType.ALL, orphanRemoval = true) @OrderBy("sortOrder, id")
    private List<Section> sections = new ArrayList<>();
    @OneToMany(mappedBy = "recruitment", cascade = CascadeType.ALL, orphanRemoval = true) @OrderBy("id")
    private List<RecruitmentSource> sources = new ArrayList<>();
}
