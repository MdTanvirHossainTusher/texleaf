package com.tesseract.texleaf.payload.request;

import jakarta.validation.constraints.NotBlank;

public final class FileRequests {

    private FileRequests() {}

    public record FileWriteRequest(@NotBlank String path, String content) {}

    public record FileCreateRequest(@NotBlank String path, String type) {}

    public record RenameRequest(@NotBlank String from, @NotBlank String to) {}
}
