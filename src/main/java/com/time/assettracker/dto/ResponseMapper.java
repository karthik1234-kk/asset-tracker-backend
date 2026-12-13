package com.time.assettracker.dto;

import com.time.assettracker.dto.Dtos.*;
import com.time.assettracker.entity.Asset;
import com.time.assettracker.entity.Assignment;
import com.time.assettracker.entity.User;
import com.time.assettracker.repository.AssetRepository;
import com.time.assettracker.repository.UserRepository;
import java.util.*;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/** Builds API responses, resolving referenced users/assets with batched lookups (no joins in MongoDB). */
@Component
public class ResponseMapper {
    private final UserRepository userRepo;
    private final AssetRepository assetRepo;

    public ResponseMapper(UserRepository userRepo, AssetRepository assetRepo) {
        this.userRepo = userRepo;
        this.assetRepo = assetRepo;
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

    public List<AssetResponse> assets(List<Asset> list) {
        Map<String, User> holders = usersById(list.stream().map(Asset::getAssignedToId).toList());
        return list.stream().map(a -> new AssetResponse(
                a.getId(), a.getName(), a.getType(), a.getStatus(),
                a.getAssignedToId() == null ? null : summary(holders.get(a.getAssignedToId())))).toList();
    }

    public AssetResponse asset(Asset a) {
        return assets(List.of(a)).get(0);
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

        return list.stream().map(a -> {
            Asset as = assetMap.get(a.getAssetId());
            AssetSummary summary = as == null
                    ? new AssetSummary(a.getAssetId(), "(deleted asset)", "-", null)
                    : new AssetSummary(as.getId(), as.getName(), as.getType(), as.getStatus());
            User assigner = a.getAssignedById() == null ? null : userMap.get(a.getAssignedById());
            return new AssignmentResponse(a.getId(), summary, summary(userMap.get(a.getUserId())), a.getStatus(),
                    a.getRequestedAt(), a.getAssignedAt(), a.getReturnedAt(), a.getReturnedBy(),
                    assigner == null ? null : assigner.getName());
        }).toList();
    }

    public AssignmentResponse assignment(Assignment a) {
        return assignments(List.of(a)).get(0);
    }
}
