package com.sarkarihub.domain;

import jakarta.persistence.*;
import jakarta.validation.constraints.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** A titled section of a post. The body is sanitized HTML written in the rich text editor. */
@Entity @Getter @Setter @NoArgsConstructor
public class Section {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) private Recruitment recruitment;
    @NotBlank @Size(max = 100) private String heading;
    @Pattern(regexp = "bar|fill|line") private String headingStyle = "bar";
    @Lob @Size(max = 60000) @Column(length = 60000) private String bodyHtml = "";
    private int sortOrder;
    private boolean visible = true;
}
