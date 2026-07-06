package com.tesseract.texleaf.controller;

import com.tesseract.texleaf.constant.SuccessCodes;
import com.tesseract.texleaf.model.entity.User;
import com.tesseract.texleaf.model.enums.ProjectRole;
import com.tesseract.texleaf.payload.common.ApiResponse;
import com.tesseract.texleaf.payload.common.ResponseBuilder;
import com.tesseract.texleaf.payload.request.GitRequests.BranchRequest;
import com.tesseract.texleaf.payload.request.GitRequests.CommitRequest;
import com.tesseract.texleaf.payload.request.GitRequests.GitCredentialsRequest;
import com.tesseract.texleaf.payload.request.GitRequests.RemoteRequest;
import com.tesseract.texleaf.payload.request.GitRequests.RevertRequest;
import com.tesseract.texleaf.payload.response.GitResponses.BranchResponse;
import com.tesseract.texleaf.payload.response.GitResponses.CommitResponse;
import com.tesseract.texleaf.payload.response.GitResponses.DiffResponse;
import com.tesseract.texleaf.payload.response.GitResponses.FileAtCommitResponse;
import com.tesseract.texleaf.payload.response.GitResponses.GitOpResponse;
import com.tesseract.texleaf.payload.response.GitResponses.GitStatusResponse;
import com.tesseract.texleaf.payload.response.GitResponses.RemoteResponse;
import com.tesseract.texleaf.service.AccessService;
import com.tesseract.texleaf.service.GitService;
import com.tesseract.texleaf.service.StorageService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.nio.file.Path;
import java.security.Principal;
import java.util.List;

@RestController
@RequestMapping("/api/projects/{id}/git")
@RequiredArgsConstructor
public class GitController {

    private final GitService git;
    private final AccessService access;
    private final StorageService storage;

    @GetMapping("/status")
    public ResponseEntity<ApiResponse<GitStatusResponse>> status(@PathVariable Long id, Principal principal) {
        return ResponseBuilder.ok(git.status(dir(id, principal, ProjectRole.VIEWER)),
                SuccessCodes.GIT_STATUS_FETCHED, "Status fetched");
    }

    @GetMapping("/log")
    public ResponseEntity<ApiResponse<List<CommitResponse>>> log(@PathVariable Long id,
                                                                 @RequestParam(defaultValue = "50") int limit,
                                                                 Principal principal) {
        return ResponseBuilder.ok(git.log(dir(id, principal, ProjectRole.VIEWER), Math.min(limit, 200)),
                SuccessCodes.GIT_LOG_FETCHED, "History fetched");
    }

    @PostMapping("/commit")
    public ResponseEntity<ApiResponse<CommitResponse>> commit(@PathVariable Long id,
                                                              @RequestBody CommitRequest request,
                                                              Principal principal) {
        User user = access.currentUser(principal);
        access.require(id, user, ProjectRole.EDITOR);
        return ResponseBuilder.created(git.commitAll(storage.projectDir(id), request.message(), user),
                SuccessCodes.COMMIT_CREATED, "Committed");
    }

    @GetMapping("/diff")
    public ResponseEntity<ApiResponse<DiffResponse>> workingDiff(@PathVariable Long id, Principal principal) {
        return ResponseBuilder.ok(new DiffResponse(git.diffWorkingTree(dir(id, principal, ProjectRole.VIEWER))),
                SuccessCodes.DIFF_FETCHED, "Working tree diff fetched");
    }

    @GetMapping("/commits/{sha}/diff")
    public ResponseEntity<ApiResponse<DiffResponse>> commitDiff(@PathVariable Long id, @PathVariable String sha,
                                                                Principal principal) {
        return ResponseBuilder.ok(new DiffResponse(git.diffOfCommit(dir(id, principal, ProjectRole.VIEWER), sha)),
                SuccessCodes.DIFF_FETCHED, "Commit diff fetched");
    }

    @GetMapping("/commits/{sha}/file")
    public ResponseEntity<ApiResponse<FileAtCommitResponse>> fileAt(@PathVariable Long id, @PathVariable String sha,
                                                                    @RequestParam String path, Principal principal) {
        String content = git.fileAtCommit(dir(id, principal, ProjectRole.VIEWER), sha, path);
        return ResponseBuilder.ok(new FileAtCommitResponse(path, sha, content),
                SuccessCodes.FILE_FETCHED, "File at revision fetched");
    }

    @PostMapping("/revert")
    public ResponseEntity<ApiResponse<GitOpResponse>> revert(@PathVariable Long id,
                                                             @Valid @RequestBody RevertRequest request,
                                                             Principal principal) {
        git.revert(dir(id, principal, ProjectRole.EDITOR), request.sha(), request.path());
        return ResponseBuilder.ok(new GitOpResponse("reverted"), SuccessCodes.REVERTED, "Reverted");
    }

    @GetMapping("/branches")
    public ResponseEntity<ApiResponse<List<BranchResponse>>> branches(@PathVariable Long id, Principal principal) {
        return ResponseBuilder.ok(git.branches(dir(id, principal, ProjectRole.VIEWER)),
                SuccessCodes.BRANCHES_FETCHED, "Branches fetched");
    }

    @PostMapping("/branches")
    public ResponseEntity<ApiResponse<BranchResponse>> createBranch(@PathVariable Long id,
                                                                    @Valid @RequestBody BranchRequest request,
                                                                    Principal principal) {
        boolean checkout = request.checkout() == null || request.checkout();
        git.createBranch(dir(id, principal, ProjectRole.EDITOR), request.name(), checkout);
        return ResponseBuilder.created(new BranchResponse(request.name(), checkout),
                SuccessCodes.BRANCH_CREATED, "Branch created");
    }

    @PostMapping("/branches/{name}/checkout")
    public ResponseEntity<ApiResponse<BranchResponse>> checkout(@PathVariable Long id, @PathVariable String name,
                                                                Principal principal) {
        git.checkoutBranch(dir(id, principal, ProjectRole.EDITOR), name);
        return ResponseBuilder.ok(new BranchResponse(name, true),
                SuccessCodes.BRANCH_SWITCHED, "Switched branch");
    }

    @GetMapping("/remote")
    public ResponseEntity<ApiResponse<RemoteResponse>> remote(@PathVariable Long id, Principal principal) {
        return ResponseBuilder.ok(new RemoteResponse(git.remoteUrl(dir(id, principal, ProjectRole.VIEWER))),
                SuccessCodes.REMOTE_FETCHED, "Remote fetched");
    }

    @PostMapping("/remote")
    public ResponseEntity<ApiResponse<RemoteResponse>> setRemote(@PathVariable Long id,
                                                                 @Valid @RequestBody RemoteRequest request,
                                                                 Principal principal) {
        git.setRemote(dir(id, principal, ProjectRole.OWNER), request.url());
        return ResponseBuilder.ok(new RemoteResponse(request.url()),
                SuccessCodes.REMOTE_SET, "Remote origin set");
    }

    @PostMapping("/push")
    public ResponseEntity<ApiResponse<GitOpResponse>> push(@PathVariable Long id,
                                                           @RequestBody GitCredentialsRequest request,
                                                           Principal principal) {
        String result = git.push(dir(id, principal, ProjectRole.EDITOR), request.username(), request.password());
        return ResponseBuilder.ok(new GitOpResponse(result), SuccessCodes.PUSHED, "Push finished");
    }

    @PostMapping("/pull")
    public ResponseEntity<ApiResponse<GitOpResponse>> pull(@PathVariable Long id,
                                                           @RequestBody GitCredentialsRequest request,
                                                           Principal principal) {
        String result = git.pull(dir(id, principal, ProjectRole.EDITOR), request.username(), request.password());
        return ResponseBuilder.ok(new GitOpResponse(result), SuccessCodes.PULLED, "Pull finished");
    }

    private Path dir(Long projectId, Principal principal, ProjectRole role) {
        access.require(projectId, access.currentUser(principal), role);
        return storage.projectDir(projectId);
    }
}
