package com.tesseract.texleaf.model.entity;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(name = "projects")
@Getter
@Setter
@NoArgsConstructor
public class Project {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Setter(AccessLevel.NONE)
    private Long id;

    @Column(nullable = false, length = 120)
    private String name;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "owner_id")
    private User owner;

    @Column(name = "root_file", nullable = false)
    private String rootFile = "main.tex";

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    /** Git remote username (stored so the user enters it only once). */
    @Column(name = "git_username")
    private String gitUsername;

    /** Git personal access token, encrypted at rest (never returned to clients). */
    @Column(name = "git_token_enc", columnDefinition = "text")
    private String gitTokenEnc;

    public void touch() {
        this.updatedAt = Instant.now();
    }
}
