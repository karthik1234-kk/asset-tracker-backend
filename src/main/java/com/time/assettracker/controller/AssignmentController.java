package com.time.assettracker.controller;

import com.time.assettracker.dto.Dtos.*;
import com.time.assettracker.entity.User;
import com.time.assettracker.service.AssignmentService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/assignments")
public class AssignmentController {
    private final AssignmentService service;

    public AssignmentController(AssignmentService service) {
        this.service = service;
    }

    /* ------------------------------ USER ------------------------------ */

    @GetMapping("/mine")
    @PreAuthorize("hasRole('USER')")
    public List<AssignmentResponse> mine(@AuthenticationPrincipal User user) {
        return service.mine(user);
    }

    @PostMapping("/request")
    @PreAuthorize("hasRole('USER')")
    @ResponseStatus(HttpStatus.CREATED)
    public AssignmentResponse request(@AuthenticationPrincipal User user, @Valid @RequestBody RequestAssetRequest req) {
        return service.request(user, req.assetId());
    }

    @PostMapping("/{id}/return")
    @PreAuthorize("hasRole('USER')")
    public AssignmentResponse returnAsset(@AuthenticationPrincipal User user, @PathVariable String id) {
        return service.returnAsset(user, id);
    }

    /* ------------------------------ ADMIN ----------------------------- */

    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public List<AssignmentResponse> all(@RequestParam(required = false) String status) {
        return service.all(status);
    }

    @PostMapping("/assign")
    @PreAuthorize("hasRole('ADMIN')")
    @ResponseStatus(HttpStatus.CREATED)
    public AssignmentResponse assign(@AuthenticationPrincipal User admin, @Valid @RequestBody AssignRequest req) {
        return service.assign(admin, req);
    }

    @PostMapping("/{id}/approve")
    @PreAuthorize("hasRole('ADMIN')")
    public AssignmentResponse approve(@AuthenticationPrincipal User admin, @PathVariable String id) {
        return service.approve(admin, id);
    }

    @PostMapping("/{id}/reject")
    @PreAuthorize("hasRole('ADMIN')")
    public AssignmentResponse reject(@PathVariable String id) {
        return service.reject(id);
    }

    @PostMapping("/{id}/unassign")
    @PreAuthorize("hasRole('ADMIN')")
    public AssignmentResponse unassign(@PathVariable String id) {
        return service.unassign(id);
    }
}
