package com.sarkarihub.domain;

import jakarta.persistence.*;
import jakarta.validation.constraints.*;
import java.time.Instant;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity @Getter @Setter @NoArgsConstructor
public class Comment {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) private Recruitment recruitment;
    @NotBlank @Size(min = 2, max = 40) private String name;
    @NotBlank @Size(min = 3, max = 500) @Column(length = 500) private String text;
    @Enumerated(EnumType.STRING) @Column(nullable = false) private Enums.CommentStatus status = Enums.CommentStatus.PENDING;
    @Size(max = 500) @Column(length = 500) private String adminReply;
    private Instant createdAt = Instant.now();
}
