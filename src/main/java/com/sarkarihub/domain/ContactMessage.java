package com.sarkarihub.domain;

import jakarta.persistence.*;
import jakarta.validation.constraints.*;
import java.time.Instant;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity @Getter @Setter @NoArgsConstructor
public class ContactMessage {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @NotBlank @Size(min = 2, max = 60) private String name;
    @NotBlank @Email @Size(max = 120) private String email;
    @Size(max = 100) private String subject;
    @NotBlank @Size(min = 5, max = 1000) @Column(length = 1000) private String message;
    @Enumerated(EnumType.STRING) @Column(nullable = false) private Enums.MessageStatus status = Enums.MessageStatus.NEW;
    private Instant createdAt = Instant.now();
}
