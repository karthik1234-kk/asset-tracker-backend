package com.time.assettracker.repository;

import com.time.assettracker.entity.Asset;
import com.time.assettracker.entity.AssetStatus;
import com.time.assettracker.entity.Assignment;
import com.time.assettracker.entity.AssignmentStatus;
import java.time.Instant;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Component;

/**
 * Single-document atomic operations. Each one is a conditional findAndModify / update, so MongoDB checks the
 * condition and applies the change in one step. This is what makes the critical business rule safe even with
 * concurrent requests (no replica-set transactions needed).
 */
@Component
public class AtomicOps {
    private final MongoTemplate mongo;

    public AtomicOps(MongoTemplate mongo) {
        this.mongo = mongo;
    }

    /** AVAILABLE -> ASSIGNED. Returns false if the asset is missing or not AVAILABLE (e.g. not yet returned). */
    public boolean lockAsset(String assetId, String userId) {
        Query q = Query.query(Criteria.where("id").is(assetId).and("status").is(AssetStatus.AVAILABLE));
        Update u = new Update().set("status", AssetStatus.ASSIGNED).set("assignedToId", userId);
        return mongo.findAndModify(q, u, Asset.class) != null;
    }

    /** ASSIGNED (to this user) -> AVAILABLE */
    public void releaseAsset(String assetId, String userId) {
        Query q = Query.query(Criteria.where("id").is(assetId)
                .and("status").is(AssetStatus.ASSIGNED).and("assignedToId").is(userId));
        mongo.updateFirst(q, new Update().set("status", AssetStatus.AVAILABLE).unset("assignedToId"), Asset.class);
    }

    /** ASSIGNED -> RETURNED; true only for the first caller. */
    public boolean closeAssignment(String id, String by, Instant now) {
        Query q = Query.query(Criteria.where("id").is(id).and("status").is(AssignmentStatus.ASSIGNED));
        Update u = new Update().set("status", AssignmentStatus.RETURNED).set("returnedAt", now).set("returnedBy", by);
        return mongo.updateFirst(q, u, Assignment.class).getModifiedCount() == 1;
    }

    /** REQUESTED -> ASSIGNED */
    public boolean activateAssignment(String id, String adminId, Instant now) {
        Query q = Query.query(Criteria.where("id").is(id).and("status").is(AssignmentStatus.REQUESTED));
        Update u = new Update().set("status", AssignmentStatus.ASSIGNED).set("assignedAt", now).set("assignedById", adminId);
        return mongo.updateFirst(q, u, Assignment.class).getModifiedCount() == 1;
    }

    /** REQUESTED -> REJECTED */
    public boolean rejectAssignment(String id) {
        Query q = Query.query(Criteria.where("id").is(id).and("status").is(AssignmentStatus.REQUESTED));
        return mongo.updateFirst(q, new Update().set("status", AssignmentStatus.REJECTED), Assignment.class)
                .getModifiedCount() == 1;
    }

    /** Updates name/type/status of an asset that is not currently ASSIGNED when the status changes. Null if no match. */
    public Asset updateAsset(String id, String name, String type, AssetStatus newStatus) {
        Criteria c = Criteria.where("id").is(id);
        Update u = new Update();
        if (name != null) u.set("name", name);
        if (type != null) u.set("type", type);
        if (newStatus != null) {
            c = c.and("status").ne(AssetStatus.ASSIGNED);
            u.set("status", newStatus);
        }
        return mongo.findAndModify(Query.query(c), u, FindAndModifyOptions.options().returnNew(true), Asset.class);
    }

    /** Deletes an asset only if it is not ASSIGNED. Null if no match. */
    public Asset removeAssetIfNotAssigned(String id) {
        Query q = Query.query(Criteria.where("id").is(id).and("status").ne(AssetStatus.ASSIGNED));
        return mongo.findAndRemove(q, Asset.class);
    }
}
