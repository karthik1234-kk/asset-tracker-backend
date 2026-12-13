package com.time.assettracker.controller;

import com.time.assettracker.dto.Dtos.*;
import com.time.assettracker.dto.ResponseMapper;
import com.time.assettracker.entity.User;
import com.time.assettracker.service.AuthService;
import jakarta.validation.Valid;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final AuthService authService;
    private final ResponseMapper mapper;

    public AuthController(AuthService authService, ResponseMapper mapper) {
        this.authService = authService;
        this.mapper = mapper;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public AuthResponse register(@Valid @RequestBody RegisterRequest req) {
        return authService.register(req);
    }

    @PostMapping("/login")
    public AuthResponse login(@Valid @RequestBody LoginRequest req) {
        return authService.login(req);
    }

    @GetMapping("/me")
    public Map<String, UserResponse> me(@AuthenticationPrincipal User user) {
        return Map.of("user", mapper.user(user));
    }
}
