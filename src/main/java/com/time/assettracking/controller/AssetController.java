package com.time.assettracking.controller;

import com.time.assettracking.dto.Dtos.*;
import com.time.assettracking.entity.User;
import com.time.assettracking.service.AssetService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@Tag(name = "Assets", description = "Asset management (create/update/delete are ADMIN only)")
@RestController
@RequestMapping("/api/assets")
public class AssetController {
    private final AssetService service;

    public AssetController(AssetService service) {
        this.service = service;
    }

    @Operation(summary = "List assets with live availability and current assignment status (any logged-in user)")
    @GetMapping
    public List<AssetResponse> list(@Parameter(hidden = true) @AuthenticationPrincipal User viewer,
                                    @RequestParam(required = false) String status) {
        return service.list(status, viewer);
    }

    @Operation(summary = "ADMIN: create an asset (status AVAILABLE or MAINTENANCE)")
    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    @ResponseStatus(HttpStatus.CREATED)
    public AssetResponse create(@Parameter(hidden = true) @AuthenticationPrincipal User admin,
                                @Valid @RequestBody AssetRequest req) {
        return service.create(req, admin);
    }

    @Operation(summary = "ADMIN: update name/type/status (status only while AVAILABLE or MAINTENANCE)")
    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public AssetResponse update(@Parameter(hidden = true) @AuthenticationPrincipal User admin,
                                @PathVariable String id, @RequestBody AssetUpdateRequest req) {
        return service.update(id, req, admin);
    }

    @Operation(summary = "ADMIN: delete an asset that is not requested or assigned")
    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public Map<String, String> delete(@PathVariable String id) {
        service.delete(id);
        return Map.of("message", "Asset deleted");
    }
}
