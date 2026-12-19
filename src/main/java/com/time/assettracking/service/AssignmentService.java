package com.time.assettracking.service;

import com.time.assettracking.dto.Dtos.*;
import com.time.assettracking.dto.ResponseMapper;
import com.time.assettracking.entity.*;
import com.time.assettracking.exception.ApiException;
import com.time.assettracking.repository.AssetRepository;
import com.time.assettracking.repository.AssignmentRepository;
import com.time.assettracking.repository.AtomicOps;
import com.time.assettracking.repository.UserRepository;
import java.time.Instant;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

/**
 * Asset lifecycle:  AVAILABLE --request--> REQUESTED --approve--> ASSIGNED --return/unassign--> AVAILABLE
 *                                          REQUESTED --reject--> AVAILABLE
 * CRITICAL RULE: an asset must be returned before it can be reassigned. Every transition is an atomic
 * conditional update (see AtomicOps), so an ASSIGNED asset can never be handed to anyone else (HTTP 409).
 */
@Service
public class AssignmentService {
    private final AssetRepository assets;
    private final AssignmentRepository assignments;
    private final UserRepository users;
    private final AtomicOps ops;
    private final ResponseMapper mapper;

    public AssignmentService(AssetRepository assets, AssignmentRepository assignments, UserRepository users,
                             AtomicOps ops, ResponseMapper mapper) {
        this.assets = assets;
        this.assignments = assignments;
        this.users = users;
        this.ops = ops;
        this.mapper = mapper;
    }

    /* ------------------------------ USER ------------------------------ */

    public List<AssignmentResponse> mine(User user) {
        return mapper.assignments(assignments.findByUserIdOrderByIdDesc(user.getId()));
    }

    public AssignmentResponse request(User user, String assetId) {
        assets.findById(assetId).orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Asset not found"));
        // AVAILABLE -> REQUESTED, atomically: only one user can win the asset
        if (!ops.moveAsset(assetId, AssetStatus.AVAILABLE, AssetStatus.REQUESTED, user.getId(), false, null)) {
            throw conflict(assetId, false);
        }
        try {
            Assignment a = new Assignment();
            a.setAssetId(assetId);
            a.setUserId(user.getId());
            a.setStatus(AssignmentStatus.REQUESTED);
            return reload(assignments.save(a).getId());
        } catch (RuntimeException e) {
            ops.moveAsset(assetId, AssetStatus.REQUESTED, AssetStatus.AVAILABLE, null, true, user.getId());
            throw e;
        }
    }

    public AssignmentResponse returnAsset(User user, String id) {
        Assignment a = assignments.findById(id)
                .filter(x -> x.getUserId().equals(user.getId()))
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Assignment not found"));
        if (a.getStatus() != AssignmentStatus.ASSIGNED) {
            throw new ApiException(HttpStatus.CONFLICT, "Only an ASSIGNED asset can be returned (current: " + a.getStatus() + ")");
        }
        closeAssignment(a, AssignmentStatus.RETURNED, "USER");
        return reload(id);
    }

    /* ------------------------------ ADMIN ----------------------------- */

    public List<AssignmentResponse> all(String status) {
        if (status == null || status.isBlank()) return mapper.assignments(assignments.findAllByOrderByIdDesc());
        try {
            return mapper.assignments(
                    assignments.findByStatusOrderByIdDesc(AssignmentStatus.valueOf(status.trim().toUpperCase())));
        } catch (IllegalArgumentException e) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid status: " + status);
        }
    }

    public AssignmentResponse assign(User admin, AssignRequest req) {
        User target = users.findById(req.userId())
                .filter(u -> u.getRole() == Role.USER)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Target user not found"));
        assets.findById(req.assetId()).orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Asset not found"));

        // Direct assignment: AVAILABLE -> ASSIGNED (rejected with 409 if the asset was not returned)
        if (ops.moveAsset(req.assetId(), AssetStatus.AVAILABLE, AssetStatus.ASSIGNED, target.getId(), false, null)) {
            try {
                Assignment a = new Assignment();
                a.setAssetId(req.assetId());
                a.setUserId(target.getId());
                a.setStatus(AssignmentStatus.ASSIGNED);
                a.setAssignedAt(Instant.now());
                a.setAssignedById(admin.getId());
                return reload(assignments.save(a).getId());
            } catch (RuntimeException e) {
                ops.moveAsset(req.assetId(), AssetStatus.ASSIGNED, AssetStatus.AVAILABLE, null, true, target.getId());
                throw e;
            }
        }

        // Not AVAILABLE: if this same user already requested it, assigning means approving that request
        Asset now = assets.findById(req.assetId()).orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Asset not found"));
        if (now.getStatus() == AssetStatus.REQUESTED && target.getId().equals(now.getAssignedToId())) {
            Assignment pending = assignments
                    .findFirstByAssetIdAndUserIdAndStatus(req.assetId(), target.getId(), AssignmentStatus.REQUESTED)
                    .orElseThrow(() -> new ApiException(HttpStatus.CONFLICT, "Pending request not found"));
            return approve(admin, pending.getId());
        }
        throw conflict(req.assetId(), true);
    }

    public AssignmentResponse approve(User admin, String id) {
        Assignment pending = assignments.findById(id)
                .filter(x -> x.getStatus() == AssignmentStatus.REQUESTED)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Pending request not found"));

        if (!ops.moveAsset(pending.getAssetId(), AssetStatus.REQUESTED, AssetStatus.ASSIGNED, null, false, pending.getUserId())) {
            throw new ApiException(HttpStatus.CONFLICT, "Asset is no longer in REQUESTED state");
        }
        boolean activated;
        try {
            activated = ops.activateAssignment(id, admin.getId(), Instant.now());
        } catch (RuntimeException e) {
            ops.moveAsset(pending.getAssetId(), AssetStatus.ASSIGNED, AssetStatus.REQUESTED, null, false, pending.getUserId());
            throw e;
        }
        if (!activated) {
            ops.moveAsset(pending.getAssetId(), AssetStatus.ASSIGNED, AssetStatus.REQUESTED, null, false, pending.getUserId());
            throw new ApiException(HttpStatus.CONFLICT, "Request is no longer pending");
        }
        return reload(id);
    }

    public AssignmentResponse reject(String id) {
        Assignment pending = assignments.findById(id)
                .filter(x -> x.getStatus() == AssignmentStatus.REQUESTED)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Pending request not found"));
        if (!ops.rejectAssignment(id, Instant.now())) {
            throw new ApiException(HttpStatus.CONFLICT, "Request is no longer pending");
        }
        ops.moveAsset(pending.getAssetId(), AssetStatus.REQUESTED, AssetStatus.AVAILABLE, null, true, pending.getUserId());
        return reload(id);
    }

    /** Admin ends an active assignment (records the return), which frees the asset. */
    public AssignmentResponse unassign(String id) {
        Assignment a = assignments.findById(id)
                .filter(x -> x.getStatus() == AssignmentStatus.ASSIGNED)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND,
                        "Active assignment not found (use reject for pending requests)"));
        closeAssignment(a, AssignmentStatus.UNASSIGNED, "ADMIN");
        return reload(id);
    }

    /* ----------------------------- helpers ---------------------------- */

    private void closeAssignment(Assignment a, AssignmentStatus to, String by) {
        if (!ops.closeAssignment(a.getId(), to, by, Instant.now())) {
            throw new ApiException(HttpStatus.CONFLICT, "Assignment is no longer active");
        }
        ops.moveAsset(a.getAssetId(), AssetStatus.ASSIGNED, AssetStatus.AVAILABLE, null, true, a.getUserId());
    }

    private ApiException conflict(String assetId, boolean forAssign) {
        Asset a = assets.findById(assetId).orElse(null);
        if (a == null) return new ApiException(HttpStatus.NOT_FOUND, "Asset not found");
        switch (a.getStatus()) {
            case ASSIGNED:
                return new ApiException(HttpStatus.CONFLICT, forAssign
                        ? "Asset is already assigned and has not been returned. It must be returned before it can be reassigned."
                        : "Asset is currently assigned and is not available");
            case REQUESTED:
                return new ApiException(HttpStatus.CONFLICT, forAssign
                        ? "Asset has a pending request from another user. Approve or reject that request first."
                        : "Asset already has a pending request");
            case MAINTENANCE:
                return new ApiException(HttpStatus.CONFLICT, "Asset is under maintenance and cannot be requested or assigned");
            default:
                return new ApiException(HttpStatus.CONFLICT, "Asset is not available");
        }
    }

    private AssignmentResponse reload(String id) {
        return mapper.assignment(assignments.findById(id).orElseThrow());
    }
}
