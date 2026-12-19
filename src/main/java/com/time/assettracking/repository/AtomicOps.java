package com.time.assettracking.repository;

import com.time.assettracking.entity.Asset;
import com.time.assettracking.entity.AssetStatus;
import com.time.assettracking.entity.Assignment;
import com.time.assettracking.entity.AssignmentStatus;
import java.time.Instant;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Component;

/**
 * Single-document atomic state transitions. Every method is a conditional findAndModify / update:
 * MongoDB checks the expected current state and applies the change in ONE step, so two concurrent
 * requests can never both succeed. This enforces the critical rule
 * "an asset must be returned before it can be reassigned" without needing replica-set transactions.
 */
@Component
public class AtomicOps {
    private final MongoTemplate mongo;

    public AtomicOps(MongoTemplate mongo) {
        this.mongo = mongo;
    }

    /**
     * Moves an asset from state "from" to state "to" only if it is currently in "from".
     * requiredHolder (optional) additionally requires the current holder; newHolder sets the holder;
     * clearHolder removes it.
     */
    public boolean moveAsset(String assetId, AssetStatus from, AssetStatus to,
                             String newHolder, boolean clearHolder, String requiredHolder) {
        Criteria c = Criteria.where("id").is(assetId).and("status").is(from);
        if (requiredHolder != null) c = c.and("assignedToId").is(requiredHolder);
        Update u = new Update().set("status", to);
        if (clearHolder) u.unset("assignedToId");
        else if (newHolder != null) u.set("assignedToId", newHolder);
        return mongo.findAndModify(Query.query(c), u, Asset.class) != null;
    }

    /** REQUESTED -> ASSIGNED (true only for the first caller) */
    public boolean activateAssignment(String id, String adminId, Instant now) {
        Query q = Query.query(Criteria.where("id").is(id).and("status").is(AssignmentStatus.REQUESTED));
        Update u = new Update().set("status", AssignmentStatus.ASSIGNED)
                .set("assignedAt", now).set("assignedById", adminId).set("updatedAt", now);
        return mongo.updateFirst(q, u, Assignment.class).getModifiedCount() == 1;
    }

    /** ASSIGNED -> RETURNED or UNASSIGNED (true only for the first caller) */
    public boolean closeAssignment(String id, AssignmentStatus to, String by, Instant now) {
        Query q = Query.query(Criteria.where("id").is(id).and("status").is(AssignmentStatus.ASSIGNED));
        Update u = new Update().set("status", to).set("returnedAt", now).set("returnedBy", by).set("updatedAt", now);
        return mongo.updateFirst(q, u, Assignment.class).getModifiedCount() == 1;
    }

    /** REQUESTED -> REJECTED */
    public boolean rejectAssignment(String id, Instant now) {
        Query q = Query.query(Criteria.where("id").is(id).and("status").is(AssignmentStatus.REQUESTED));
        Update u = new Update().set("status", AssignmentStatus.REJECTED).set("updatedAt", now);
        return mongo.updateFirst(q, u, Assignment.class).getModifiedCount() == 1;
    }

    /** Edits name/type, and the status only while the asset is AVAILABLE or MAINTENANCE. Null if no match. */
    public Asset updateAsset(String id, String name, String type, AssetStatus newStatus) {
        Criteria c = Criteria.where("id").is(id);
        Update u = new Update();
        if (name != null) u.set("name", name);
        if (type != null) u.set("type", type);
        if (newStatus != null) {
            c = c.and("status").in(AssetStatus.AVAILABLE, AssetStatus.MAINTENANCE);
            u.set("status", newStatus);
        }
        return mongo.findAndModify(Query.query(c), u, FindAndModifyOptions.options().returnNew(true), Asset.class);
    }

    /** Deletes an asset only if it is AVAILABLE or MAINTENANCE. Null if no match. */
    public Asset removeAssetIfFree(String id) {
        Query q = Query.query(Criteria.where("id").is(id)
                .and("status").in(AssetStatus.AVAILABLE, AssetStatus.MAINTENANCE));
        return mongo.findAndRemove(q, Asset.class);
    }
}
