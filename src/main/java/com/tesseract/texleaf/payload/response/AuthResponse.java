package com.tesseract.texleaf.payload.response;

public record AuthResponse(String accessToken, UserResponse user) {
    public static AuthResponse of(String token, UserResponse user) {
        return new AuthResponse(token, user);
    }
}
