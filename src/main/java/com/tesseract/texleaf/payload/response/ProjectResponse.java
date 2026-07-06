package com.tesseract.texleaf.payload.response;

import com.tesseract.texleaf.model.entity.Project;
import com.tesseract.texleaf.model.enums.ProjectRole;

public record ProjectResponse(
        Long id,
        String name,
        String rootFile,
        String owner,
        String myRole,
        long createdAt,
        long updatedAt
) {
    public static ProjectResponse from(Project project, ProjectRole role) {
        return new ProjectResponse(
                project.getId(),
                project.getName(),
                project.getRootFile(),
                project.getOwner().getUsername(),
                role.name(),
                project.getCreatedAt().toEpochMilli(),
                project.getUpdatedAt().toEpochMilli());
    }
}
