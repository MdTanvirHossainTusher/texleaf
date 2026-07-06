package com.tesseract.texleaf.controller;

import com.tesseract.texleaf.constant.SuccessCodes;
import com.tesseract.texleaf.model.enums.ProjectRole;
import com.tesseract.texleaf.payload.common.ApiResponse;
import com.tesseract.texleaf.payload.common.ResponseBuilder;
import com.tesseract.texleaf.payload.request.FileRequests.FileCreateRequest;
import com.tesseract.texleaf.payload.request.FileRequests.FileWriteRequest;
import com.tesseract.texleaf.payload.request.FileRequests.RenameRequest;
import com.tesseract.texleaf.payload.response.FileResponses.FileContentResponse;
import com.tesseract.texleaf.payload.response.FileResponses.FileNode;
import com.tesseract.texleaf.payload.response.FileResponses.FileOpResponse;
import com.tesseract.texleaf.service.AccessService;
import com.tesseract.texleaf.service.FileService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.security.Principal;
import java.util.List;

@RestController
@RequestMapping("/api/projects/{id}/files")
@RequiredArgsConstructor
public class FileController {

    private final FileService files;
    private final AccessService access;

    @GetMapping
    public ResponseEntity<ApiResponse<List<FileNode>>> tree(@PathVariable Long id, Principal principal) {
        requireRole(id, principal, ProjectRole.VIEWER);
        return ResponseBuilder.ok(files.tree(id), SuccessCodes.FILE_TREE_FETCHED, "File tree fetched");
    }

    @GetMapping("/content")
    public ResponseEntity<ApiResponse<FileContentResponse>> read(@PathVariable Long id,
                                                                 @RequestParam String path,
                                                                 Principal principal) {
        requireRole(id, principal, ProjectRole.VIEWER);
        return ResponseBuilder.ok(new FileContentResponse(path, files.read(id, path)),
                SuccessCodes.FILE_FETCHED, "File fetched");
    }

    /** Raw bytes (for images and other binary assets). */
    @GetMapping("/raw")
    public ResponseEntity<byte[]> raw(@PathVariable Long id, @RequestParam String path, Principal principal) {
        requireRole(id, principal, ProjectRole.VIEWER);
        String contentType = MediaType.APPLICATION_OCTET_STREAM_VALUE;
        String lower = path.toLowerCase();
        if (lower.endsWith(".png")) contentType = MediaType.IMAGE_PNG_VALUE;
        else if (lower.endsWith(".jpg") || lower.endsWith(".jpeg")) contentType = MediaType.IMAGE_JPEG_VALUE;
        else if (lower.endsWith(".gif")) contentType = MediaType.IMAGE_GIF_VALUE;
        else if (lower.endsWith(".pdf")) contentType = MediaType.APPLICATION_PDF_VALUE;
        return ResponseEntity.ok().header("Content-Type", contentType).body(files.readBytes(id, path));
    }

    @PutMapping("/content")
    public ResponseEntity<ApiResponse<FileOpResponse>> write(@PathVariable Long id,
                                                             @Valid @RequestBody FileWriteRequest request,
                                                             Principal principal) {
        requireRole(id, principal, ProjectRole.EDITOR);
        files.write(id, request.path(), request.content());
        return ResponseBuilder.ok(new FileOpResponse("saved", request.path()),
                SuccessCodes.FILE_SAVED, "File saved");
    }

    @PostMapping
    public ResponseEntity<ApiResponse<FileOpResponse>> create(@PathVariable Long id,
                                                              @Valid @RequestBody FileCreateRequest request,
                                                              Principal principal) {
        requireRole(id, principal, ProjectRole.EDITOR);
        files.create(id, request.path(), "folder".equals(request.type()));
        return ResponseBuilder.created(new FileOpResponse("created", request.path()),
                SuccessCodes.FILE_CREATED, "Created");
    }

    @DeleteMapping
    public ResponseEntity<ApiResponse<FileOpResponse>> delete(@PathVariable Long id,
                                                              @RequestParam String path,
                                                              Principal principal) {
        requireRole(id, principal, ProjectRole.EDITOR);
        files.delete(id, path);
        return ResponseBuilder.ok(new FileOpResponse("deleted", path),
                SuccessCodes.FILE_DELETED, "Deleted");
    }

    @PostMapping("/rename")
    public ResponseEntity<ApiResponse<FileOpResponse>> rename(@PathVariable Long id,
                                                              @Valid @RequestBody RenameRequest request,
                                                              Principal principal) {
        requireRole(id, principal, ProjectRole.EDITOR);
        files.rename(id, request.from(), request.to());
        return ResponseBuilder.ok(new FileOpResponse("renamed", request.to()),
                SuccessCodes.FILE_RENAMED, "Renamed");
    }

    @PostMapping("/upload")
    public ResponseEntity<ApiResponse<FileOpResponse>> upload(@PathVariable Long id,
                                                              @RequestParam("file") MultipartFile file,
                                                              @RequestParam(value = "dir", defaultValue = "") String dir,
                                                              Principal principal) throws IOException {
        requireRole(id, principal, ProjectRole.EDITOR);
        String filename = file.getOriginalFilename() == null ? "upload.bin"
                : file.getOriginalFilename().replaceAll(".*[/\\\\]", "");
        String path = dir.isBlank() ? filename : dir + "/" + filename;
        files.writeBytes(id, path, file.getBytes());
        return ResponseBuilder.created(new FileOpResponse("uploaded", path),
                SuccessCodes.FILE_UPLOADED, "Uploaded");
    }

    private void requireRole(Long projectId, Principal principal, ProjectRole role) {
        access.require(projectId, access.currentUser(principal), role);
    }
}
