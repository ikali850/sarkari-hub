package com.sarkarihub.domain;

import jakarta.persistence.*;
import jakarta.validation.constraints.*;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Getter
@Setter
@NoArgsConstructor
public class Organization {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @NotBlank
    @Size(max = 160)
    private String name;
    @NotBlank
    @Size(max = 20)
    @Pattern(regexp = "[A-Za-z0-9 ._-]+", message = "Use letters, digits, space, dot, dash only")
    @Column(unique = true)
    private String shortName;
    @Column(unique = true)
    private String slug;
    @Size(max = 60)
    private String type;
    @Size(max = 60)
    @Size(max = 60)
    private String state;
    @Size(max = 15)
    @Pattern(regexp = "^$|[0-9+ -]{7,15}", message = "Enter a valid mobile number")
    private String mobile;
    @Email
    @Size(max = 120)
    private String email;
    @Size(max = 255)
    private String address;
    @Size(max = 2000)
    @Column(length = 2000)
    private String organizationDescription;
    @Size(max = 255)
    @Pattern(regexp = "^$|^https?://.+", message = "Must start with http:// or https://")
    private String website;
    @Min(1)
    @Max(5)
    private int importance = 3;
    private boolean monitoringEnabled = true;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Enums.ScanFrequency scanFrequency = Enums.ScanFrequency.DAILY;
    private Instant lastScanAt;
    @OneToMany(mappedBy = "organization", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id")
    private List<OrganizationSource> sources = new ArrayList<>();
}
