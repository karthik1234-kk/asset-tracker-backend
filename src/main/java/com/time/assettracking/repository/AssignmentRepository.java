package com.time.assettracking.repository;

import com.time.assettracking.entity.Assignment;
import com.time.assettracking.entity.AssignmentStatus;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface AssignmentRepository extends MongoRepository<Assignment, String> {
    List<Assignment> findAllByOrderByIdDesc();
    List<Assignment> findByStatusOrderByIdDesc(AssignmentStatus status);
    List<Assignment> findByUserIdOrderByIdDesc(String userId);
    Optional<Assignment> findFirstByAssetIdAndUserIdAndStatus(String assetId, String userId, AssignmentStatus status);
    List<Assignment> findByAssetIdInAndStatusIn(Collection<String> assetIds, Collection<AssignmentStatus> statuses);
}
