package com.tesseract.texleaf.service;

import com.tesseract.texleaf.exception.TexleafException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Owns the on-disk layout: one directory per project (a git working tree).
 * Build output lives in .texleaf/ inside the project dir and is git-ignored.
 */
@Service
public class StorageService {

    public static final String OUTPUT_DIR = ".texleaf";

    private final Path root;

    public StorageService(@Value("${app.storage.root}") String rootDir) {
        this.root = Path.of(rootDir).toAbsolutePath().normalize();
        try {
            Files.createDirectories(root);
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot create storage root " + root, e);
        }
    }

    public Path projectDir(Long projectId) {
        return root.resolve(String.valueOf(projectId));
    }

    public Path outputDir(Long projectId) {
        return projectDir(projectId).resolve(OUTPUT_DIR);
    }

    /**
     * Resolves a user-supplied relative path inside the project dir,
     * rejecting traversal outside the project and access to git/output internals.
     */
    public Path resolve(Long projectId, String relativePath) {
        if (relativePath == null || relativePath.isBlank()) {
            throw TexleafException.invalidPath("(blank)");
        }
        Path projectDir = projectDir(projectId);
        Path resolved = projectDir.resolve(relativePath).normalize();
        if (!resolved.startsWith(projectDir) || resolved.equals(projectDir)) {
            throw TexleafException.invalidPath(relativePath);
        }
        Path rel = projectDir.relativize(resolved);
        String first = rel.getName(0).toString();
        if (first.equals(".git") || first.equals(OUTPUT_DIR)) {
            throw TexleafException.reservedPath(relativePath);
        }
        return resolved;
    }
}
