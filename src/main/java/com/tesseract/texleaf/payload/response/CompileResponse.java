package com.tesseract.texleaf.payload.response;

import java.util.List;

public record CompileResponse(
        boolean compiled,
        String log,
        List<CompileErrorDetail> errors,
        boolean pdfAvailable
) {
    public record CompileErrorDetail(String file, int line, String message) {}
}
