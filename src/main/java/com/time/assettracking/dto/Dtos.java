package com.time.assettracking.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.time.assettracking.entity.AssetStatus;
import com.time.assettracking.entity.AssignmentStatus;
import com.time.assettracking.entity.Role;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Instant;

/** Request/response bodies. Ids are serialised as "_id" so the existing React frontend works unchanged. */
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
    public record UserResponse(@JsonProperty("_id") String id, String name, String email, Role role) {}
    public record UserSummary(@JsonProperty("_id") String id, String name, String email) {}
    public record AuthResponse(String token, UserResponse user) {}
    public record AssetSummary(@JsonProperty("_id") String id, String name, String type, AssetStatus status) {}
    public record HolderSummary(String id, String name, String email, String state) {}

    /** assignmentId = open (REQUESTED/ASSIGNED) record of this asset; holder is only filled for ADMIN viewers. */
    public record AssetResponse(@JsonProperty("_id") String id, String name, String type, AssetStatus status,
                                String assignmentId, boolean mine, HolderSummary holder) {}

    public record AssignmentResponse(@JsonProperty("_id") String id, AssetSummary asset, UserSummary user,
                                     AssignmentStatus status, Instant createdAt, Instant assignedAt,
                                     Instant returnedAt, Instant updatedAt, String returnedBy, String assignedBy) {}
}
