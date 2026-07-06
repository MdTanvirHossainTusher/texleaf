package com.tesseract.texleaf.payload.common;

public record ApiResponse<T>(
        boolean success,
        String code,
        String message,
        T data,
        Pagination pagination,
        ResponseMetadata metadata,
        ErrorResponse error
) {
    public static <T> ApiResponse<T> success(String code, String message,
                                             T data, Pagination pagination, ResponseMetadata metadata) {
        return new ApiResponse<>(true, code, message, data, pagination, metadata, null);
    }

    public static <T> ApiResponse<T> ok(T data) {
        return new ApiResponse<>(true, null, null, data, null, ResponseMetadata.now(), null);
    }

    public static <T> ApiResponse<T> failure(ErrorResponse error) {
        return new ApiResponse<>(false, null, null, null, null, null, error);
    }
}
