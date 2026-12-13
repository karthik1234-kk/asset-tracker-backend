package com.time.assettracker.dto;

import com.time.assettracker.entity.AssetStatus;
import com.time.assettracker.entity.AssignmentStatus;
import com.time.assettracker.entity.Role;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Instant;

public final class Dtos {
    private Dtos() {}

    // ----- requests -----
    public record RegisterRequest(
            @NotBlank(message = "name is required") String name,
            @NotBlank(message = "email is required") @Email(message = "email is invalid") String email,
            @NotBlank(message = "password is required") @Size(min = 6, message = "Password must be at least 6 characters") String password,
            String role,
            String adminCode) {}

    public record LoginRequest(
            @NotBlank(message = "email is required") String email,
            @NotBlank(message = "password is required") String password) {}

    public record AssetRequest(
            @NotBlank(message = "name is required") String name,
            @NotBlank(message = "type is required") String type,
            String status) {}

    public record AssetUpdateRequest(String name, String type, String status) {}

    public record RequestAssetRequest(@NotBlank(message = "assetId is required") String assetId) {}

    public record AssignRequest(
            @NotBlank(message = "assetId is required") String assetId,
            @NotBlank(message = "userId is required") String userId) {}

    // ----- responses -----
    public record UserResponse(String id, String name, String email, Role role) {}
    public record UserSummary(String id, String name, String email) {}
    public record AuthResponse(String token, UserResponse user) {}
    public record AssetSummary(String id, String name, String type, AssetStatus status) {}
    public record AssetResponse(String id, String name, String type, AssetStatus status, UserSummary assignedTo) {}
    public record AssignmentResponse(String id, AssetSummary asset, UserSummary user, AssignmentStatus status,
                                     Instant requestedAt, Instant assignedAt, Instant returnedAt,
                                     String returnedBy, String assignedBy) {}
}
