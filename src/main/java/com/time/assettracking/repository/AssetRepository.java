package com.time.assettracking.repository;

import com.time.assettracking.entity.Asset;
import com.time.assettracking.entity.AssetStatus;
import java.util.List;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface AssetRepository extends MongoRepository<Asset, String> {
    List<Asset> findAllByOrderByIdDesc();
    List<Asset> findByStatusOrderByIdDesc(AssetStatus status);
}
