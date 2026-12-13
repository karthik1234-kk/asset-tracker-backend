package com.time.assettracker.service;

import com.time.assettracker.dto.Dtos.*;
import com.time.assettracker.dto.ResponseMapper;
import com.time.assettracker.entity.*;
import com.time.assettracker.exception.ApiException;
import com.time.assettracker.repository.AssetRepository;
import com.time.assettracker.repository.AssignmentRepository;
import com.time.assettracker.repository.AtomicOps;
import com.time.assettracker.repository.UserRepository;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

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
        Asset asset = assets.findById(assetId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Asset not found"));
        if (asset.getStatus() != AssetStatus.AVAILABLE) {
            throw new ApiException(HttpStatus.CONFLICT, "Asset is not available (status: " + asset.getStatus() + ")");
        }
        if (assignments.findFirstByAssetIdAndUserIdAndStatus(assetId, user.getId(), AssignmentStatus.REQUESTED).isPresent()) {
            throw new ApiException(HttpStatus.CONFLICT, "You already have a pending request for this asset");
        }
        Assignment a = new Assignment();
        a.setAssetId(assetId);
        a.setUserId(user.getId());
        a.setStatus(AssignmentStatus.REQUESTED);
        return mapper.assignment(assignments.save(a));
    }

    public AssignmentResponse returnAsset(User user, String id) {
        Assignment a = assignments.findById(id)
                .filter(x -> x.getUserId().equals(user.getId()) && x.getStatus() == AssignmentStatus.ASSIGNED)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND,
                        "No active assignment found for you with this id"));
        closeAssignment(a, "USER");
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

        lockAsset(req.assetId(), target.getId()); // throws 409 when the asset has not been returned
        try {
            // Reuse the user's pending request for this asset, if any
            Optional<Assignment> pending = assignments.findFirstByAssetIdAndUserIdAndStatus(
                    req.assetId(), target.getId(), AssignmentStatus.REQUESTED);
            String resultId;
            if (pending.isPresent() && ops.activateAssignment(pending.get().getId(), admin.getId(), Instant.now())) {
                resultId = pending.get().getId();
            } else {
                Assignment a = new Assignment();
                a.setAssetId(req.assetId());
                a.setUserId(target.getId());
                a.setStatus(AssignmentStatus.ASSIGNED);
                a.setAssignedAt(Instant.now());
                a.setAssignedById(admin.getId());
                resultId = assignments.save(a).getId();
            }
            return reload(resultId);
        } catch (RuntimeException e) {
            ops.releaseAsset(req.assetId(), target.getId()); // undo the lock (no multi-document transaction)
            throw e;
        }
    }

    public AssignmentResponse approve(User admin, String id) {
        Assignment pending = assignments.findById(id)
                .filter(x -> x.getStatus() == AssignmentStatus.REQUESTED)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Pending request not found"));

        lockAsset(pending.getAssetId(), pending.getUserId()); // throws 409 when not returned
        boolean activated;
        try {
            activated = ops.activateAssignment(id, admin.getId(), Instant.now());
        } catch (RuntimeException e) {
            ops.releaseAsset(pending.getAssetId(), pending.getUserId());
            throw e;
        }
        if (!activated) { // request was rejected/approved by someone else in the meantime
            ops.releaseAsset(pending.getAssetId(), pending.getUserId());
            throw new ApiException(HttpStatus.CONFLICT, "Request is no longer pending");
        }
        return reload(id);
    }

    public AssignmentResponse reject(String id) {
        if (!ops.rejectAssignment(id)) throw new ApiException(HttpStatus.NOT_FOUND, "Pending request not found");
        return reload(id);
    }

    /** Admin records the return of an active assignment, which frees the asset. */
    public AssignmentResponse unassign(String id) {
        Assignment a = assignments.findById(id)
                .filter(x -> x.getStatus() == AssignmentStatus.ASSIGNED)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND,
                        "Active assignment not found (use reject for pending requests)"));
        closeAssignment(a, "ADMIN");
        return reload(id);
    }

    /* ----------------------------- helpers ---------------------------- */

    /**
     * CRITICAL BUSINESS RULE: an asset must be returned before it can be assigned to anyone else.
     * One atomic findAndModify with the condition status == AVAILABLE; if nothing matches, the asset is not free.
     */
    private void lockAsset(String assetId, String userId) {
        if (ops.lockAsset(assetId, userId)) return;

        Asset existing = assets.findById(assetId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Asset not found"));
        if (existing.getStatus() == AssetStatus.ASSIGNED) {
            throw new ApiException(HttpStatus.CONFLICT,
                    "Asset is already assigned and has not been returned. It must be returned before it can be reassigned.");
        }
        throw new ApiException(HttpStatus.CONFLICT, "Asset is not available (status: " + existing.getStatus() + ")");
    }

    private void closeAssignment(Assignment a, String by) {
        if (!ops.closeAssignment(a.getId(), by, Instant.now())) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Active assignment not found");
        }
        ops.releaseAsset(a.getAssetId(), a.getUserId());
    }

    private AssignmentResponse reload(String id) {
        return mapper.assignment(assignments.findById(id).orElseThrow());
    }
}
