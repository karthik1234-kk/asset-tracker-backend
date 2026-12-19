package com.time.assettracking.controller;

import com.time.assettracking.dto.Dtos.*;
import com.time.assettracking.entity.User;
import com.time.assettracking.service.AssignmentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@Tag(name = "Assignments", description = "Requests, assignments and returns")
@RestController
@RequestMapping("/api/assignments")
public class AssignmentController {
    private final AssignmentService service;

    public AssignmentController(AssignmentService service) {
        this.service = service;
    }

    /* ------------------------------ USER ------------------------------ */

    @Operation(summary = "USER: my requests and assignments (history included)")
    @GetMapping("/my")
    @PreAuthorize("hasRole('USER')")
    public List<AssignmentResponse> mine(@Parameter(hidden = true) @AuthenticationPrincipal User user) {
        return service.mine(user);
    }

    @Operation(summary = "USER: request an AVAILABLE asset")
    @PostMapping("/request")
    @PreAuthorize("hasRole('USER')")
    @ResponseStatus(HttpStatus.CREATED)
    public AssignmentResponse request(@Parameter(hidden = true) @AuthenticationPrincipal User user,
                                      @Valid @RequestBody RequestAssetRequest req) {
        return service.request(user, req.assetId());
    }

    @Operation(summary = "USER: mark my assigned asset as returned")
    @PatchMapping("/{id}/return")
    @PreAuthorize("hasRole('USER')")
    public AssignmentResponse returnAsset(@Parameter(hidden = true) @AuthenticationPrincipal User user,
                                          @PathVariable String id) {
        return service.returnAsset(user, id);
    }

    /* ------------------------------ ADMIN ----------------------------- */

    @Operation(summary = "ADMIN: all requests and assignments")
    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public List<AssignmentResponse> all(@RequestParam(required = false) String status) {
        return service.all(status);
    }

    @Operation(summary = "ADMIN: assign an asset to a user (409 if the asset has not been returned)")
    @PostMapping("/assign")
    @PreAuthorize("hasRole('ADMIN')")
    @ResponseStatus(HttpStatus.CREATED)
    public AssignmentResponse assign(@Parameter(hidden = true) @AuthenticationPrincipal User admin,
                                     @Valid @RequestBody AssignRequest req) {
        return service.assign(admin, req);
    }

    @Operation(summary = "ADMIN: approve a pending request")
    @PatchMapping("/{id}/approve")
    @PreAuthorize("hasRole('ADMIN')")
    public AssignmentResponse approve(@Parameter(hidden = true) @AuthenticationPrincipal User admin,
                                      @PathVariable String id) {
        return service.approve(admin, id);
    }

    @Operation(summary = "ADMIN: reject a pending request")
    @PatchMapping("/{id}/reject")
    @PreAuthorize("hasRole('ADMIN')")
    public AssignmentResponse reject(@PathVariable String id) {
        return service.reject(id);
    }

    @Operation(summary = "ADMIN: unassign an active assignment (asset becomes AVAILABLE)")
    @PatchMapping("/{id}/unassign")
    @PreAuthorize("hasRole('ADMIN')")
    public AssignmentResponse unassign(@PathVariable String id) {
        return service.unassign(id);
    }
}
