package com.tesseract.texleaf.controller;

import com.tesseract.texleaf.constant.SuccessCodes;
import com.tesseract.texleaf.model.entity.Project;
import com.tesseract.texleaf.model.entity.User;
import com.tesseract.texleaf.model.enums.ProjectRole;
import com.tesseract.texleaf.payload.common.ApiResponse;
import com.tesseract.texleaf.payload.common.ResponseBuilder;
import com.tesseract.texleaf.payload.request.ProjectRequests.CloneProjectRequest;
import com.tesseract.texleaf.payload.request.ProjectRequests.CreateProjectRequest;
import com.tesseract.texleaf.payload.request.ProjectRequests.MemberRequest;
import com.tesseract.texleaf.payload.request.ProjectRequests.UpdateProjectRequest;
import com.tesseract.texleaf.payload.response.MemberResponse;
import com.tesseract.texleaf.payload.response.ProjectResponse;
import com.tesseract.texleaf.service.AccessService;
import com.tesseract.texleaf.service.ProjectService;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;
import java.security.Principal;
import java.util.List;

@RestController
@RequestMapping("/api/projects")
@RequiredArgsConstructor
public class ProjectController {

    private final ProjectService projectService;
    private final AccessService access;

    @GetMapping
    public ResponseEntity<ApiResponse<List<ProjectResponse>>> list(Principal principal) {
        return ResponseBuilder.ok(projectService.listFor(access.currentUser(principal)),
                SuccessCodes.PROJECTS_FETCHED, "Projects fetched");
    }

    @PostMapping
    public ResponseEntity<ApiResponse<ProjectResponse>> create(@Valid @RequestBody CreateProjectRequest request,
                                                               Principal principal) {
        return ResponseBuilder.created(
                projectService.create(access.currentUser(principal), request.name(), request.template()),
                SuccessCodes.PROJECT_CREATED, "Project created");
    }

    @PostMapping("/clone")
    public ResponseEntity<ApiResponse<ProjectResponse>> cloneFromGit(@Valid @RequestBody CloneProjectRequest request,
                                                                     Principal principal) {
        String name = (request.name() == null || request.name().isBlank())
                ? request.url().replaceAll("\\.git$", "").replaceAll(".*/", "")
                : request.name();
        return ResponseBuilder.created(
                projectService.cloneFromGit(access.currentUser(principal), name, request.url(),
                        request.username(), request.password()),
                SuccessCodes.PROJECT_CLONED, "Repository cloned as new project");
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<ProjectResponse>> get(@PathVariable Long id, Principal principal) {
        User user = access.currentUser(principal);
        Project project = access.require(id, user, ProjectRole.VIEWER);
        return ResponseBuilder.ok(ProjectResponse.from(project, access.roleOf(id, user)),
                SuccessCodes.PROJECT_FETCHED, "Project fetched");
    }

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<ProjectResponse>> update(@PathVariable Long id,
                                                               @RequestBody UpdateProjectRequest request,
                                                               Principal principal) {
        User user = access.currentUser(principal);
        Project project = access.require(id, user, ProjectRole.EDITOR);
        return ResponseBuilder.ok(
                projectService.update(project, access.roleOf(id, user), request.name(), request.rootFile()),
                SuccessCodes.PROJECT_UPDATED, "Project updated");
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> delete(@PathVariable Long id, Principal principal) {
        Project project = access.require(id, access.currentUser(principal), ProjectRole.OWNER);
        projectService.delete(project);
        return ResponseBuilder.ok(null, SuccessCodes.PROJECT_DELETED, "Project deleted");
    }

    @GetMapping("/{id}/zip")
    public void zip(@PathVariable Long id, Principal principal, HttpServletResponse response) throws IOException {
        Project project = access.require(id, access.currentUser(principal), ProjectRole.VIEWER);
        response.setContentType("application/zip");
        response.setHeader("Content-Disposition",
                "attachment; filename=\"" + project.getName().replaceAll("[^a-zA-Z0-9_-]", "_") + ".zip\"");
        projectService.writeZip(id, response.getOutputStream());
    }

    @GetMapping("/{id}/members")
    public ResponseEntity<ApiResponse<List<MemberResponse>>> members(@PathVariable Long id, Principal principal) {
        access.require(id, access.currentUser(principal), ProjectRole.VIEWER);
        return ResponseBuilder.ok(projectService.listMembers(id),
                SuccessCodes.MEMBERS_FETCHED, "Members fetched");
    }

    @PostMapping("/{id}/members")
    public ResponseEntity<ApiResponse<MemberResponse>> addMember(@PathVariable Long id,
                                                                 @Valid @RequestBody MemberRequest request,
                                                                 Principal principal) {
        Project project = access.require(id, access.currentUser(principal), ProjectRole.OWNER);
        return ResponseBuilder.ok(projectService.addMember(project, request.user(), request.role()),
                SuccessCodes.MEMBER_ADDED, "Collaborator added");
    }

    @DeleteMapping("/{id}/members/{userId}")
    public ResponseEntity<ApiResponse<Void>> removeMember(@PathVariable Long id, @PathVariable Long userId,
                                                          Principal principal) {
        Project project = access.require(id, access.currentUser(principal), ProjectRole.OWNER);
        projectService.removeMember(project, userId);
        return ResponseBuilder.ok(null, SuccessCodes.MEMBER_REMOVED, "Collaborator removed");
    }
}
