package com.tesseract.texleaf.payload.request;

import jakarta.validation.constraints.NotBlank;

public final class GitRequests {

    private GitRequests() {}

    public record CommitRequest(String message) {}

    public record BranchRequest(@NotBlank String name, Boolean checkout) {}

    public record RemoteRequest(@NotBlank String url) {}

    public record GitCredentialsRequest(String username, String password) {}

    public record RevertRequest(@NotBlank String sha, String path) {}
}
