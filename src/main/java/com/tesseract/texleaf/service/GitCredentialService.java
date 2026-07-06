package com.tesseract.texleaf.service;

import com.tesseract.texleaf.model.entity.Project;
import com.tesseract.texleaf.repository.ProjectRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Stores and resolves per-project Git credentials.
 * The token is held encrypted; it is never returned to clients — only used
 * server-side for push/pull.
 */
@Service
@RequiredArgsConstructor
public class GitCredentialService {

    private final ProjectRepository projects;
    private final CryptoService crypto;

    public record Credentials(String username, String token) {}

    /**
     * Saves the username, and the token only when a new one is supplied
     * (blank token keeps the existing one, so users can update the username alone).
     */
    @Transactional
    public void save(Project project, String username, String token) {
        project.setGitUsername(username == null || username.isBlank() ? null : username.strip());
        if (token != null && !token.isBlank()) {
            project.setGitTokenEnc(crypto.encrypt(token.strip()));
        }
        projects.save(project);
    }

    @Transactional
    public void clear(Project project) {
        project.setGitUsername(null);
        project.setGitTokenEnc(null);
        projects.save(project);
    }

    public boolean hasStoredCredentials(Project project) {
        return project.getGitTokenEnc() != null;
    }

    /**
     * Resolves the credentials to use for a Git operation: a username/token supplied
     * in the request wins (one-off override), otherwise the stored ones are used.
     */
    public Credentials resolve(Project project, String requestUsername, String requestToken) {
        if (requestUsername != null && !requestUsername.isBlank()) {
            return new Credentials(requestUsername.strip(), requestToken == null ? "" : requestToken);
        }
        String token = project.getGitTokenEnc() == null ? null : crypto.decrypt(project.getGitTokenEnc());
        return new Credentials(project.getGitUsername(), token);
    }
}
