package com.tesseract.texleaf.payload.common;

import com.tesseract.texleaf.constant.ErrorCodes;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.util.List;

public final class ResponseBuilder {

    private ResponseBuilder() {}

    public static <T> ResponseEntity<ApiResponse<T>> ok(T data) {
        return build(HttpStatus.OK, data, null, null, null);
    }

    public static <T> ResponseEntity<ApiResponse<T>> ok(T data, Pagination pagination) {
        return build(HttpStatus.OK, data, pagination, null, null);
    }

    public static <T> ResponseEntity<ApiResponse<T>> ok(T data, String code, String message) {
        return build(HttpStatus.OK, data, null, code, message);
    }

    public static <T> ResponseEntity<ApiResponse<T>> ok(T data, Pagination pagination, String code, String message) {
        return build(HttpStatus.OK, data, pagination, code, message);
    }

    public static <T> ResponseEntity<ApiResponse<T>> created(T data) {
        return build(HttpStatus.CREATED, data, null, null, null);
    }

    public static <T> ResponseEntity<ApiResponse<T>> created(T data, String code, String message) {
        return build(HttpStatus.CREATED, data, null, code, message);
    }

    private static <T> ResponseEntity<ApiResponse<T>> build(
            HttpStatus status, T data, Pagination pagination, String code, String message) {
        return ResponseEntity.status(status)
                .body(ApiResponse.success(code, message, data, pagination, ResponseMetadata.now()));
    }

    public static <T> ResponseEntity<ApiResponse<T>> error(HttpStatus status, String code, String message) {
        return ResponseEntity.status(status)
                .body(ApiResponse.failure(ErrorResponse.of(code, message)));
    }

    public static <T> ResponseEntity<ApiResponse<T>> error(HttpStatus status, String code,
                                                           String message, List<ErrorDetail> details) {
        return ResponseEntity.status(status)
                .body(ApiResponse.failure(ErrorResponse.of(code, message, details)));
    }

    public static <T> ResponseEntity<ApiResponse<T>> notFound(String message) {
        return error(HttpStatus.NOT_FOUND, ErrorCodes.NOT_FOUND, message);
    }

    public static <T> ResponseEntity<ApiResponse<T>> conflict(String message) {
        return error(HttpStatus.CONFLICT, ErrorCodes.CONFLICT, message);
    }

    public static <T> ResponseEntity<ApiResponse<T>> badRequest(String message) {
        return error(HttpStatus.BAD_REQUEST, ErrorCodes.BAD_REQUEST, message);
    }

    public static <T> ResponseEntity<ApiResponse<T>> validationError(List<ErrorDetail> details) {
        String message = details.size() == 1
                ? details.getFirst().message()
                : details.size() + " validation errors occurred";
        return error(HttpStatus.UNPROCESSABLE_ENTITY, ErrorCodes.VALIDATION_ERROR, message, details);
    }

    public static <T> ResponseEntity<ApiResponse<T>> validationError(String field, String code, String message) {
        return validationError(List.of(ErrorDetail.of(field, code, message)));
    }

    public static <T> ResponseEntity<ApiResponse<T>> internalError(String message) {
        return error(HttpStatus.INTERNAL_SERVER_ERROR, ErrorCodes.INTERNAL_ERROR,
                message != null ? message : "An unexpected error occurred");
    }
}
