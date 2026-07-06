package com.tesseract.texleaf.payload.common;

import java.util.List;

public record ErrorResponse(String code, String message, List<ErrorDetail> details) {

    public static ErrorResponse of(String code, String message) {
        return new ErrorResponse(code, message, null);
    }

    public static ErrorResponse of(String code, String message, List<ErrorDetail> details) {
        return new ErrorResponse(code, message, details);
    }
}
