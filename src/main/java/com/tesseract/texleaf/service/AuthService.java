package com.tesseract.texleaf.service;

import com.tesseract.texleaf.exception.TexleafException;
import com.tesseract.texleaf.model.entity.User;
import com.tesseract.texleaf.payload.request.AuthRequests.LoginRequest;
import com.tesseract.texleaf.payload.request.AuthRequests.RegisterRequest;
import com.tesseract.texleaf.payload.response.AuthResponse;
import com.tesseract.texleaf.payload.response.UserResponse;
import com.tesseract.texleaf.repository.UserRepository;
import com.tesseract.texleaf.security.JwtService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        if (users.existsByUsername(request.username())) throw TexleafException.usernameTaken(request.username());
        if (users.existsByEmail(request.email())) throw TexleafException.emailTaken(request.email());
        User user = new User();
        user.setUsername(request.username());
        user.setEmail(request.email());
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        users.save(user);
        return AuthResponse.of(jwtService.generate(user.getUsername()), UserResponse.from(user));
    }

    public AuthResponse login(LoginRequest request) {
        User user = users.findByUsernameOrEmail(request.username(), request.username())
                .orElseThrow(TexleafException::invalidCredentials);
        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw TexleafException.invalidCredentials();
        }
        return AuthResponse.of(jwtService.generate(user.getUsername()), UserResponse.from(user));
    }
}
