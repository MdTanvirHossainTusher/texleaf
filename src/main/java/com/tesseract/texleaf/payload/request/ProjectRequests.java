package com.tesseract.texleaf.payload.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public final class ProjectRequests {

    private ProjectRequests() {}

    public record CreateProjectRequest(
            @NotBlank @Size(max = 120) String name,
            String template) {}

    public record CloneProjectRequest(
            @NotBlank String url,
            String name,
            String username,
            String password) {}

    public record UpdateProjectRequest(String name, String rootFile) {}

    public record MemberRequest(
            @NotBlank String user,
            String role) {}
}
