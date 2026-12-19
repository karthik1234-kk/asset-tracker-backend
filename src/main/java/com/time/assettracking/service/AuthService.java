package com.time.assettracking.service;

import com.time.assettracking.dto.Dtos.*;
import com.time.assettracking.dto.ResponseMapper;
import com.time.assettracking.entity.Role;
import com.time.assettracking.entity.User;
import com.time.assettracking.exception.ApiException;
import com.time.assettracking.repository.UserRepository;
import com.time.assettracking.security.JwtService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class AuthService {
    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final JwtService jwt;
    private final ResponseMapper mapper;
    private final String adminCode;

    public AuthService(UserRepository users, PasswordEncoder encoder, JwtService jwt, ResponseMapper mapper,
                       @Value("${app.admin-registration-code}") String adminCode) {
        this.users = users;
        this.encoder = encoder;
        this.jwt = jwt;
        this.mapper = mapper;
        this.adminCode = adminCode;
    }

    public AuthResponse register(RegisterRequest req) {
        Role role = Role.USER;
        if (req.role() != null && !req.role().isBlank()) {
            try {
                role = Role.valueOf(req.role().trim().toUpperCase());
            } catch (IllegalArgumentException e) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Role must be USER or ADMIN");
            }
        }
        // When ADMIN_REGISTRATION_CODE is configured it is mandatory; when empty, ADMIN sign-up is open (demo/local mode)
        boolean codeRequired = adminCode != null && !adminCode.isBlank();
        if (role == Role.ADMIN && codeRequired && !adminCode.equals(req.adminCode())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Invalid admin registration code");
        }
        String email = req.email().trim().toLowerCase();
        if (users.existsByEmail(email)) {
            throw new ApiException(HttpStatus.CONFLICT, "Email already registered");
        }
        User user = new User();
        user.setName(req.name().trim());
        user.setEmail(email);
        user.setPassword(encoder.encode(req.password()));
        user.setRole(role);
        user = users.save(user); // unique index on email also guards against a simultaneous duplicate
        return new AuthResponse(jwt.generateToken(user), mapper.user(user));
    }

    public AuthResponse login(LoginRequest req) {
        User user = users.findByEmail(req.email().trim().toLowerCase())
                .filter(u -> encoder.matches(req.password(), u.getPassword()))
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Invalid credentials"));
        return new AuthResponse(jwt.generateToken(user), mapper.user(user));
    }
}
