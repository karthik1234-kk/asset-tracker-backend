package com.time.assettracking.dto;

import com.time.assettracking.dto.Dtos.*;
import com.time.assettracking.entity.Asset;
import com.time.assettracking.entity.Assignment;
import com.time.assettracking.entity.AssignmentStatus;
import com.time.assettracking.entity.Role;
import com.time.assettracking.entity.User;
import com.time.assettracking.repository.AssetRepository;
import com.time.assettracking.repository.AssignmentRepository;
import com.time.assettracking.repository.UserRepository;
import java.util.*;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/** Builds API responses, resolving referenced users/assets with batched lookups (no joins in MongoDB). */
@Component
public class ResponseMapper {
    private final UserRepository userRepo;
    private final AssetRepository assetRepo;
    private final AssignmentRepository assignmentRepo;

    public ResponseMapper(UserRepository userRepo, AssetRepository assetRepo, AssignmentRepository assignmentRepo) {
        this.userRepo = userRepo;
        this.assetRepo = assetRepo;
        this.assignmentRepo = assignmentRepo;
    }

    public UserResponse user(User u) {
        return new UserResponse(u.getId(), u.getName(), u.getEmail(), u.getRole());
    }

    private UserSummary summary(User u) {
        return u == null ? null : new UserSummary(u.getId(), u.getName(), u.getEmail());
    }

    private Map<String, User> usersById(Collection<String> ids) {
        Set<String> clean = ids.stream().filter(Objects::nonNull).collect(Collectors.toSet());
        Map<String, User> map = new HashMap<>();
        if (!clean.isEmpty()) userRepo.findAllById(clean).forEach(u -> map.put(u.getId(), u));
        return map;
    }

    /** viewer may be null (then mine=false and no holder details). Holder details are ADMIN-only. */
    public List<AssetResponse> assets(List<Asset> list, User viewer) {
        List<String> ids = list.stream().map(Asset::getId).toList();
        Map<String, Assignment> open = new HashMap<>();
        if (!ids.isEmpty()) {
            for (Assignment a : assignmentRepo.findByAssetIdInAndStatusIn(
                    ids, List.of(AssignmentStatus.REQUESTED, AssignmentStatus.ASSIGNED))) {
                open.put(a.getAssetId(), a);
            }
        }
        boolean admin = viewer != null && viewer.getRole() == Role.ADMIN;
        Map<String, User> holders = new HashMap<>();
        if (admin) holders = usersById(open.values().stream().map(Assignment::getUserId).toList());

        List<AssetResponse> out = new ArrayList<>();
        for (Asset a : list) {
            Assignment o = open.get(a.getId());
            boolean mine = o != null && viewer != null && o.getUserId().equals(viewer.getId());
            HolderSummary holder = null;
            if (admin && o != null) {
                User u = holders.get(o.getUserId());
                if (u != null) holder = new HolderSummary(u.getId(), u.getName(), u.getEmail(), o.getStatus().name());
            }
            out.add(new AssetResponse(a.getId(), a.getName(), a.getType(), a.getStatus(),
                    o == null ? null : o.getId(), mine, holder));
        }
        return out;
    }

    public AssetResponse asset(Asset a, User viewer) {
        return assets(List.of(a), viewer).get(0);
    }

    public List<AssignmentResponse> assignments(List<Assignment> list) {
        Set<String> assetIds = list.stream().map(Assignment::getAssetId).collect(Collectors.toSet());
        Map<String, Asset> assetMap = new HashMap<>();
        assetRepo.findAllById(assetIds).forEach(a -> assetMap.put(a.getId(), a));

        List<String> userIds = new ArrayList<>();
        for (Assignment a : list) {
            userIds.add(a.getUserId());
            userIds.add(a.getAssignedById());
        }
        Map<String, User> userMap = usersById(userIds);

        List<AssignmentResponse> out = new ArrayList<>();
        for (Assignment a : list) {
            Asset as = assetMap.get(a.getAssetId());
            AssetSummary summary = as == null
                    ? new AssetSummary(a.getAssetId(), "(deleted asset)", "-", null)
                    : new AssetSummary(as.getId(), as.getName(), as.getType(), as.getStatus());
            User assigner = a.getAssignedById() == null ? null : userMap.get(a.getAssignedById());
            out.add(new AssignmentResponse(a.getId(), summary, summary(userMap.get(a.getUserId())), a.getStatus(),
                    a.getRequestedAt(), a.getAssignedAt(), a.getReturnedAt(), a.getUpdatedAt(), a.getReturnedBy(),
                    assigner == null ? null : assigner.getName()));
        }
        return out;
    }

    public AssignmentResponse assignment(Assignment a) {
        return assignments(List.of(a)).get(0);
    }
}
