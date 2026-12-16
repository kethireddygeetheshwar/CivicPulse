package com.civicpulse;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.query.*;
import org.springframework.stereotype.Component;
import org.springframework.http.HttpStatus;

/** Development/trusted-gateway identity. Headers are assertions, not cryptographic credentials. */
@Component
public class ActorContext {
    private final MongoTemplate mongo;
    public ActorContext(MongoTemplate mongo) { this.mongo=mongo; }
    public User current(HttpServletRequest request) {
        String id=request.getHeader("X-User-Id"); String rawRole=request.getHeader("X-User-Role");
        if(id==null||rawRole==null) throw new ApiException(HttpStatus.UNAUTHORIZED,"MISSING_ACTOR","X-User-Id and X-User-Role are required.");
        if(!id.matches("[A-Za-z0-9._-]{1,80}")) throw ApiException.badRequest("X-User-Id must be 1–80 letters, digits, dots, underscores or hyphens.");
        UserRole role;
        try {role=UserRole.valueOf(rawRole);} catch(IllegalArgumentException e) {throw ApiException.badRequest("X-User-Role must be CITIZEN, FIXER or WARD_ADMIN.");}
        User user=mongo.findAndModify(Query.query(Criteria.where("_id").is(id)),
            new Update().setOnInsert("role",role).setOnInsert("trustScore",0L).setOnInsert("reliabilityScore",0L),
            FindAndModifyOptions.options().upsert(true).returnNew(true),User.class);
        if(user==null) throw ApiException.conflict("Unable to establish actor. Retry.");
        if(user.role!=role) throw ApiException.forbidden("Role differs from the existing user. Use the registered role.");
        return user;
    }
}
