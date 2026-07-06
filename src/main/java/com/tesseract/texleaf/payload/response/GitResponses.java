package com.tesseract.texleaf.payload.response;

import java.util.List;

public final class GitResponses {

    private GitResponses() {}

    public record CommitResponse(String sha, String shortSha, String message, String author, long when) {}

    public record GitStatusResponse(String branch, List<String> added, List<String> modified,
                                    List<String> untracked, List<String> missing, boolean clean) {}

    public record BranchResponse(String name, boolean current) {}

    public record DiffResponse(String diff) {}

    public record FileAtCommitResponse(String path, String sha, String content) {}

    public record RemoteResponse(String url, String username, boolean hasCredentials) {}

    public record GitOpResponse(String result) {}
}
