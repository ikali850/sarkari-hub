package com.sarkarihub.domain;

import jakarta.persistence.*;
import jakarta.validation.constraints.*;
import java.time.Instant;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity @Table(name = "app_user") @Getter @Setter @NoArgsConstructor
public class AppUser {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @NotBlank @Email @Size(max = 120) @Column(unique = true, nullable = false) private String email;
    @NotBlank @Size(max = 80) @Column(nullable = false) private String name;
    @Column(nullable = false) private String passwordHash;
    @Enumerated(EnumType.STRING) @Column(nullable = false) private Enums.Role role = Enums.Role.EDITOR;
    private boolean enabled = true;
    private int failedAttempts;
    private Instant lockedUntil;
}
