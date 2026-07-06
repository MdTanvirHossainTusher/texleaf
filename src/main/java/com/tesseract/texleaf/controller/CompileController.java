package com.tesseract.texleaf.controller;

import com.tesseract.texleaf.constant.SuccessCodes;
import com.tesseract.texleaf.exception.TexleafException;
import com.tesseract.texleaf.model.entity.Project;
import com.tesseract.texleaf.model.enums.ProjectRole;
import com.tesseract.texleaf.payload.common.ApiResponse;
import com.tesseract.texleaf.payload.common.ResponseBuilder;
import com.tesseract.texleaf.payload.response.CompileResponse;
import com.tesseract.texleaf.service.AccessService;
import com.tesseract.texleaf.service.CompileService;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.FileSystemResource;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.nio.file.Path;
import java.security.Principal;

@RestController
@RequestMapping("/api/projects/{id}")
@RequiredArgsConstructor
public class CompileController {

    private final CompileService compiler;
    private final AccessService access;

    @PostMapping("/compile")
    public ResponseEntity<ApiResponse<CompileResponse>> compile(@PathVariable Long id, Principal principal) {
        Project project = access.require(id, access.currentUser(principal), ProjectRole.VIEWER);
        return ResponseBuilder.ok(compiler.compile(project),
                SuccessCodes.COMPILE_FINISHED, "Compile finished");
    }

    @GetMapping("/pdf")
    public ResponseEntity<FileSystemResource> pdf(@PathVariable Long id, Principal principal) {
        Project project = access.require(id, access.currentUser(principal), ProjectRole.VIEWER);
        if (!compiler.pdfExists(project)) throw TexleafException.pdfNotFound();
        Path pdf = compiler.pdfPath(project);
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header("Content-Disposition", "inline; filename=\"" + pdf.getFileName() + "\"")
                .body(new FileSystemResource(pdf));
    }
}
