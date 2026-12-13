package com.time.assettracker.repository;

import com.time.assettracker.entity.Assignment;
import com.time.assettracker.entity.AssignmentStatus;
import java.util.List;
import java.util.Optional;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface AssignmentRepository extends MongoRepository<Assignment, String> {
    List<Assignment> findAllByOrderByIdDesc();
    List<Assignment> findByStatusOrderByIdDesc(AssignmentStatus status);
    List<Assignment> findByUserIdOrderByIdDesc(String userId);
    Optional<Assignment> findFirstByAssetIdAndUserIdAndStatus(String assetId, String userId, AssignmentStatus status);
    boolean existsByAssetIdAndStatusNot(String assetId, AssignmentStatus status);
    long deleteByAssetIdAndStatus(String assetId, AssignmentStatus status);
}
