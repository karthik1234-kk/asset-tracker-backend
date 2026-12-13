package com.time.assettracker.controller;

import com.time.assettracker.dto.Dtos.UserResponse;
import com.time.assettracker.dto.ResponseMapper;
import com.time.assettracker.entity.Role;
import com.time.assettracker.repository.UserRepository;
import java.util.List;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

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

    /** USER accounts, for the admin's "assign" dropdown */
    @GetMapping
    public List<UserResponse> list() {
        return users.findByRoleOrderByNameAsc(Role.USER).stream().map(mapper::user).toList();
    }
}
