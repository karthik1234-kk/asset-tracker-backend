package com.time.assettracking.controller;

import com.time.assettracking.dto.Dtos.*;
import com.time.assettracking.dto.ResponseMapper;
import com.time.assettracking.entity.User;
import com.time.assettracking.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@Tag(name = "Authentication", description = "Register, login and current user")
@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final AuthService authService;
    private final ResponseMapper mapper;

    public AuthController(AuthService authService, ResponseMapper mapper) {
        this.authService = authService;
        this.mapper = mapper;
    }

    @Operation(summary = "Register a USER or ADMIN (ADMIN needs the admin registration code when one is configured)")
    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public AuthResponse register(@Valid @RequestBody RegisterRequest req) {
        return authService.register(req);
    }

    @Operation(summary = "Login and receive a JWT")
    @PostMapping("/login")
    public AuthResponse login(@Valid @RequestBody LoginRequest req) {
        return authService.login(req);
    }

    @Operation(summary = "Current logged-in user")
    @GetMapping("/me")
    public Map<String, UserResponse> me(@Parameter(hidden = true) @AuthenticationPrincipal User user) {
        return Map.of("user", mapper.user(user));
    }
}
