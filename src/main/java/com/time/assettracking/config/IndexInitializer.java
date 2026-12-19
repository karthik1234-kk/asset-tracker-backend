package com.time.assettracking.config;

import com.time.assettracking.entity.Assignment;
import com.time.assettracking.entity.User;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.index.Index;
import org.springframework.stereotype.Component;

/** Creates MongoDB indexes after start-up; never prevents the application from starting. */
@Component
public class IndexInitializer {
    private static final Logger log = LoggerFactory.getLogger(IndexInitializer.class);
    private final MongoTemplate mongo;

    public IndexInitializer(MongoTemplate mongo) {
        this.mongo = mongo;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void createIndexes() {
        try {
            mongo.indexOps(User.class).ensureIndex(new Index().on("email", Sort.Direction.ASC).unique());
            mongo.indexOps(Assignment.class).ensureIndex(new Index().on("assetId", Sort.Direction.ASC));
            mongo.indexOps(Assignment.class).ensureIndex(new Index().on("userId", Sort.Direction.ASC));
            log.info("MongoDB indexes ensured");
        } catch (Exception e) {
            log.warn("Could not create MongoDB indexes (is MongoDB reachable and MONGO_URI correct?): {}", e.getMessage());
        }
    }
}
