package com.tesseract.texleaf.payload.common;

import com.fasterxml.jackson.annotation.JsonProperty;

public record Pagination(
        @JsonProperty("next_cursor") String nextCursor,
        @JsonProperty("has_next") boolean hasNext
) {
    public static Pagination of(String nextCursor, boolean hasNext) {
        return new Pagination(nextCursor, hasNext);
    }
}
