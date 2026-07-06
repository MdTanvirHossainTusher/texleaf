package com.tesseract.texleaf.controller;

import com.tesseract.texleaf.constant.SuccessCodes;
import com.tesseract.texleaf.payload.common.ApiResponse;
import com.tesseract.texleaf.payload.common.ResponseBuilder;
import com.tesseract.texleaf.payload.request.AuthRequests.LoginRequest;
import com.tesseract.texleaf.payload.request.AuthRequests.RegisterRequest;
import com.tesseract.texleaf.payload.response.AuthResponse;
import com.tesseract.texleaf.payload.response.UserResponse;
import com.tesseract.texleaf.service.AccessService;
import com.tesseract.texleaf.service.AuthService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;
    private final AccessService access;

    @PostMapping("/register")
    public ResponseEntity<ApiResponse<AuthResponse>> register(@Valid @RequestBody RegisterRequest request) {
        return ResponseBuilder.created(authService.register(request),
                SuccessCodes.USER_REGISTERED, "User registered successfully");
    }

    @PostMapping("/login")
    public ResponseEntity<ApiResponse<AuthResponse>> login(@Valid @RequestBody LoginRequest request) {
        return ResponseBuilder.ok(authService.login(request),
                SuccessCodes.LOGIN_SUCCESS, "Login successful");
    }

    @GetMapping("/me")
    public ResponseEntity<ApiResponse<UserResponse>> me(Principal principal) {
        return ResponseBuilder.ok(UserResponse.from(access.currentUser(principal)),
                SuccessCodes.USER_FETCHED, "Current user fetched");
    }
}
