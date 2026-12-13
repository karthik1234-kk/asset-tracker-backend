package com.time.assettracker.service;

import com.time.assettracker.dto.Dtos.*;
import com.time.assettracker.dto.ResponseMapper;
import com.time.assettracker.entity.Asset;
import com.time.assettracker.entity.AssetStatus;
import com.time.assettracker.entity.AssignmentStatus;
import com.time.assettracker.exception.ApiException;
import com.time.assettracker.repository.AssetRepository;
import com.time.assettracker.repository.AssignmentRepository;
import com.time.assettracker.repository.AtomicOps;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
public class AssetService {
    private final AssetRepository assets;
    private final AssignmentRepository assignments;
    private final AtomicOps ops;
    private final ResponseMapper mapper;

    public AssetService(AssetRepository assets, AssignmentRepository assignments, AtomicOps ops, ResponseMapper mapper) {
        this.assets = assets;
        this.assignments = assignments;
        this.ops = ops;
        this.mapper = mapper;
    }

    /** Availability is always read live from the database. */
    public List<AssetResponse> list(String status) {
        List<Asset> result = (status == null || status.isBlank())
                ? assets.findAllByOrderByIdDesc()
                : assets.findByStatusOrderByIdDesc(parseStatus(status));
        return mapper.assets(result);
    }

    public AssetResponse create(AssetRequest req) {
        AssetStatus status = req.status() == null || req.status().isBlank() ? AssetStatus.AVAILABLE : parseStatus(req.status());
        if (status == AssetStatus.ASSIGNED) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "New assets can only be AVAILABLE or MAINTENANCE; assign them to make them ASSIGNED");
        }
        Asset asset = new Asset();
        asset.setName(req.name().trim());
        asset.setType(req.type().trim());
        asset.setStatus(status);
        return mapper.asset(assets.save(asset));
    }

    public AssetResponse update(String id, AssetUpdateRequest req) {
        Asset current = find(id);
        String name = req.name() != null && !req.name().isBlank() ? req.name().trim() : null;
        String type = req.type() != null && !req.type().isBlank() ? req.type().trim() : null;

        AssetStatus newStatus = null;
        if (req.status() != null && !req.status().isBlank()) {
            AssetStatus requested = parseStatus(req.status());
            if (requested != current.getStatus()) {
                if (current.getStatus() == AssetStatus.ASSIGNED) {
                    throw new ApiException(HttpStatus.CONFLICT,
                            "Asset is assigned. It must be returned before its status can change.");
                }
                if (requested == AssetStatus.ASSIGNED) {
                    throw new ApiException(HttpStatus.BAD_REQUEST,
                            "Status can only be set to AVAILABLE or MAINTENANCE manually");
                }
                newStatus = requested;
            }
        }
        if (name == null && type == null && newStatus == null) return mapper.asset(current);

        Asset updated = ops.updateAsset(id, name, type, newStatus);
        if (updated == null) {
            throw new ApiException(HttpStatus.CONFLICT, "Asset was assigned or removed in the meantime");
        }
        return mapper.asset(updated);
    }

    public void delete(String id) {
        Asset asset = find(id);
        if (asset.getStatus() == AssetStatus.ASSIGNED) {
            throw new ApiException(HttpStatus.CONFLICT, "Cannot delete an asset that is currently assigned");
        }
        if (assignments.existsByAssetIdAndStatusNot(id, AssignmentStatus.REQUESTED)) {
            throw new ApiException(HttpStatus.CONFLICT,
                    "Asset has assignment history and cannot be deleted; set it to MAINTENANCE instead");
        }
        if (ops.removeAssetIfNotAssigned(id) == null) {
            throw new ApiException(HttpStatus.CONFLICT, "Asset was assigned in the meantime");
        }
        assignments.deleteByAssetIdAndStatus(id, AssignmentStatus.REQUESTED);
    }

    private Asset find(String id) {
        return assets.findById(id).orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Asset not found"));
    }

    private AssetStatus parseStatus(String s) {
        try {
            return AssetStatus.valueOf(s.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid status: " + s);
        }
    }
}
