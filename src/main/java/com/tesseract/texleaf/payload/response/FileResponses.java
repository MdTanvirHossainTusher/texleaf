package com.tesseract.texleaf.payload.response;

import java.util.List;

public final class FileResponses {

    private FileResponses() {}

    public record FileNode(String name, String path, String type, List<FileNode> children) {}

    public record FileContentResponse(String path, String content) {}

    public record FileOpResponse(String status, String path) {}
}
