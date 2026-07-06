package com.tesseract.texleaf.payload.common;

public record ErrorDetail(String field, String type, String message) {
    public static ErrorDetail of(String field, String type, String message) {
        return new ErrorDetail(field, type, message);
    }
}
