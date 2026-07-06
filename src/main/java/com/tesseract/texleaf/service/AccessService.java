package com.tesseract.texleaf.service;

import com.tesseract.texleaf.exception.TexleafException;
import com.tesseract.texleaf.model.entity.Project;
import com.tesseract.texleaf.model.entity.ProjectMember;
import com.tesseract.texleaf.model.entity.User;
import com.tesseract.texleaf.model.enums.ProjectRole;
import com.tesseract.texleaf.repository.ProjectMemberRepository;
import com.tesseract.texleaf.repository.ProjectRepository;
import com.tesseract.texleaf.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.Principal;

/**
 * Resolves the current user and enforces per-project role checks.
 * Role hierarchy: OWNER > EDITOR > VIEWER.
 */
@Service
@RequiredArgsConstructor
public class AccessService {

    private final UserRepository users;
    private final ProjectRepository projects;
    private final ProjectMemberRepository members;

    public User currentUser(Principal principal) {
        if (principal == null) throw TexleafException.unauthorized("Not authenticated");
        return users.findByUsername(principal.getName())
                .orElseThrow(() -> TexleafException.unauthorized("Unknown user"));
    }

    public Project project(Long projectId) {
        return projects.findById(projectId)
                .orElseThrow(() -> TexleafException.projectNotFound(projectId));
    }

    public ProjectRole roleOf(Long projectId, User user) {
        return members.findByProjectIdAndUserId(projectId, user.getId())
                .map(ProjectMember::getRole)
                .orElseThrow(() -> TexleafException.accessDenied("member"));
    }

    /** Returns the project if the user has at least the required role, else throws. */
    public Project require(Long projectId, User user, ProjectRole atLeast) {
        Project project = project(projectId);
        if (!roleOf(projectId, user).atLeast(atLeast)) {
            throw TexleafException.accessDenied(atLeast.name());
        }
        return project;
    }
}
