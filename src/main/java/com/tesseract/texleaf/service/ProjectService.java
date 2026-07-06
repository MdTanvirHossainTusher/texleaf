package com.tesseract.texleaf.service;

import com.tesseract.texleaf.exception.TexleafException;
import com.tesseract.texleaf.model.entity.Project;
import com.tesseract.texleaf.model.entity.ProjectMember;
import com.tesseract.texleaf.model.entity.User;
import com.tesseract.texleaf.model.enums.ProjectRole;
import com.tesseract.texleaf.payload.response.MemberResponse;
import com.tesseract.texleaf.payload.response.ProjectResponse;
import com.tesseract.texleaf.repository.ProjectMemberRepository;
import com.tesseract.texleaf.repository.ProjectRepository;
import com.tesseract.texleaf.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.FileSystemUtils;

import java.io.IOException;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ProjectService {

    private final ProjectRepository projects;
    private final ProjectMemberRepository members;
    private final UserRepository users;
    private final StorageService storage;
    private final GitService git;
    private final TemplateService templates;

    public List<ProjectResponse> listFor(User user) {
        return members.findByUserId(user.getId()).stream()
                .map(m -> ProjectResponse.from(m.getProject(), m.getRole()))
                .sorted(Comparator.comparingLong(ProjectResponse::updatedAt).reversed())
                .toList();
    }

    @Transactional
    public ProjectResponse create(User owner, String name, String template) {
        Project project = saveProject(owner, name);
        Path dir = storage.projectDir(project.getId());
        try {
            Files.createDirectories(dir);
            git.init(dir);
            TemplateService.Template tpl = templates.get(template);
            for (Map.Entry<String, String> file : tpl.files().entrySet()) {
                Files.writeString(dir.resolve(file.getKey()), file.getValue());
            }
            project.setRootFile(tpl.mainFile());
            git.commitAll(dir, "Initial commit", owner);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return ProjectResponse.from(project, ProjectRole.OWNER);
    }

    @Transactional
    public ProjectResponse cloneFromGit(User owner, String name, String url, String username, String password) {
        Project project = saveProject(owner, name);
        Path dir = storage.projectDir(project.getId());
        try {
            git.cloneInto(url, dir, username, password);
        } catch (RuntimeException e) {
            // DB rollback is automatic; clean the half-cloned dir
            FileSystemUtils.deleteRecursively(dir.toFile());
            throw e;
        }
        // pick a sensible root file if main.tex doesn't exist
        if (!Files.exists(dir.resolve("main.tex"))) {
            try (Stream<Path> stream = Files.walk(dir, 3)) {
                stream.filter(p -> p.toString().endsWith(".tex"))
                        .filter(p -> !p.startsWith(dir.resolve(".git")))
                        .findFirst()
                        .ifPresent(p -> project.setRootFile(dir.relativize(p).toString()));
            } catch (IOException ignored) {
            }
        }
        return ProjectResponse.from(project, ProjectRole.OWNER);
    }

    private Project saveProject(User owner, String name) {
        Project project = new Project();
        project.setName(name.strip());
        project.setOwner(owner);
        projects.save(project);

        ProjectMember member = new ProjectMember();
        member.setProject(project);
        member.setUser(owner);
        member.setRole(ProjectRole.OWNER);
        members.save(member);
        return project;
    }

    @Transactional
    public ProjectResponse update(Project project, ProjectRole role, String name, String rootFile) {
        if (name != null && !name.isBlank()) project.setName(name.strip());
        if (rootFile != null && !rootFile.isBlank()) {
            storage.resolve(project.getId(), rootFile); // validates the path
            project.setRootFile(rootFile);
        }
        project.touch();
        projects.save(project);
        return ProjectResponse.from(project, role);
    }

    @Transactional
    public void delete(Project project) {
        members.deleteByProjectId(project.getId());
        projects.delete(project);
        FileSystemUtils.deleteRecursively(storage.projectDir(project.getId()).toFile());
    }

    public List<MemberResponse> listMembers(Long projectId) {
        return members.findByProjectId(projectId).stream()
                .map(MemberResponse::from)
                .toList();
    }

    @Transactional
    public MemberResponse addMember(Project project, String usernameOrEmail, String roleName) {
        User target = users.findByUsernameOrEmail(usernameOrEmail, usernameOrEmail)
                .orElseThrow(() -> TexleafException.notFound("No user found for: " + usernameOrEmail));
        ProjectRole role;
        try {
            role = ProjectRole.valueOf(roleName == null ? "EDITOR" : roleName.toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new TexleafException(com.tesseract.texleaf.constant.ErrorCodes.INVALID_ROLE,
                    "Role must be EDITOR or VIEWER", org.springframework.http.HttpStatus.BAD_REQUEST);
        }
        if (role == ProjectRole.OWNER) throw TexleafException.badRequest("Cannot grant OWNER role");

        ProjectMember member = members.findByProjectIdAndUserId(project.getId(), target.getId())
                .orElseGet(() -> {
                    ProjectMember m = new ProjectMember();
                    m.setProject(project);
                    m.setUser(target);
                    return m;
                });
        if (member.getRole() == ProjectRole.OWNER) throw TexleafException.badRequest("Cannot change the owner's role");
        member.setRole(role);
        members.save(member);
        return MemberResponse.from(member);
    }

    @Transactional
    public void removeMember(Project project, Long userId) {
        ProjectMember member = members.findByProjectIdAndUserId(project.getId(), userId)
                .orElseThrow(() -> new TexleafException(
                        com.tesseract.texleaf.constant.ErrorCodes.MEMBER_NOT_FOUND,
                        "Not a member of this project", org.springframework.http.HttpStatus.NOT_FOUND));
        if (member.getRole() == ProjectRole.OWNER) throw TexleafException.badRequest("Cannot remove the owner");
        members.delete(member);
    }

    /** Streams the project working tree (minus .git and build output) as a ZIP. */
    public void writeZip(Long projectId, OutputStream out) {
        Path dir = storage.projectDir(projectId);
        try (ZipOutputStream zip = new ZipOutputStream(out); Stream<Path> stream = Files.walk(dir)) {
            for (Path path : stream.filter(Files::isRegularFile).toList()) {
                Path rel = dir.relativize(path);
                String first = rel.getName(0).toString();
                if (first.equals(".git") || first.equals(StorageService.OUTPUT_DIR)) continue;
                zip.putNextEntry(new ZipEntry(rel.toString()));
                Files.copy(path, zip);
                zip.closeEntry();
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
