package com.time.assettracking.controller;

import com.time.assettracking.dto.Dtos.UserResponse;
import com.time.assettracking.dto.ResponseMapper;
import com.time.assettracking.entity.Role;
import com.time.assettracking.repository.UserRepository;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Users", description = "ADMIN only")
@RestController
@RequestMapping("/api/users")
@PreAuthorize("hasRole('ADMIN')")
public class UserController {
    private final UserRepository users;
    private final ResponseMapper mapper;

    public UserController(UserRepository users, ResponseMapper mapper) {
        this.users = users;
        this.mapper = mapper;
    }

    @Operation(summary = "List USER accounts (for the assign dropdown)")
    @GetMapping
    public List<UserResponse> list() {
        return users.findByRoleOrderByNameAsc(Role.USER).stream().map(mapper::user).toList();
    }
}
