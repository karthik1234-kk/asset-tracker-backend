package com.time.assettracking.service;

import com.time.assettracking.dto.Dtos.*;
import com.time.assettracking.dto.ResponseMapper;
import com.time.assettracking.entity.Asset;
import com.time.assettracking.entity.AssetStatus;
import com.time.assettracking.entity.User;
import com.time.assettracking.exception.ApiException;
import com.time.assettracking.repository.AssetRepository;
import com.time.assettracking.repository.AtomicOps;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
public class AssetService {
    private final AssetRepository assets;
    private final AtomicOps ops;
    private final ResponseMapper mapper;

    public AssetService(AssetRepository assets, AtomicOps ops, ResponseMapper mapper) {
        this.assets = assets;
        this.ops = ops;
        this.mapper = mapper;
    }

    /** Availability and current assignment status are always read live from the database. */
    public List<AssetResponse> list(String status, User viewer) {
        List<Asset> result = (status == null || status.isBlank())
                ? assets.findAllByOrderByIdDesc()
                : assets.findByStatusOrderByIdDesc(parseStatus(status));
        return mapper.assets(result, viewer);
    }

    public AssetResponse create(AssetRequest req, User admin) {
        AssetStatus status = req.status() == null || req.status().isBlank() ? AssetStatus.AVAILABLE : parseStatus(req.status());
        if (status != AssetStatus.AVAILABLE && status != AssetStatus.MAINTENANCE) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "New asset status must be AVAILABLE or MAINTENANCE");
        }
        Asset asset = new Asset();
        asset.setName(req.name().trim());
        asset.setType(req.type().trim());
        asset.setStatus(status);
        return mapper.asset(assets.save(asset), admin);
    }

    public AssetResponse update(String id, AssetUpdateRequest req, User admin) {
        Asset current = find(id);
        String name = req.name() != null && !req.name().isBlank() ? req.name().trim() : null;
        String type = req.type() != null && !req.type().isBlank() ? req.type().trim() : null;

        AssetStatus newStatus = null;
        if (req.status() != null && !req.status().isBlank()) {
            AssetStatus requested = parseStatus(req.status());
            if (requested != current.getStatus()) {
                boolean currentFree = current.getStatus() == AssetStatus.AVAILABLE || current.getStatus() == AssetStatus.MAINTENANCE;
                boolean requestedFree = requested == AssetStatus.AVAILABLE || requested == AssetStatus.MAINTENANCE;
                if (!currentFree || !requestedFree) {
                    throw new ApiException(HttpStatus.CONFLICT,
                            "Status of a requested/assigned asset changes only via request, assign, return or unassign");
                }
                newStatus = requested;
            }
        }
        if (name == null && type == null && newStatus == null) return mapper.asset(current, admin);

        Asset updated = ops.updateAsset(id, name, type, newStatus);
        if (updated == null) {
            throw new ApiException(HttpStatus.CONFLICT, "Asset was requested or assigned in the meantime");
        }
        return mapper.asset(updated, admin);
    }

    public void delete(String id) {
        find(id);
        if (ops.removeAssetIfFree(id) == null) {
            throw new ApiException(HttpStatus.CONFLICT, "Cannot delete an asset that is requested or assigned");
        }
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
