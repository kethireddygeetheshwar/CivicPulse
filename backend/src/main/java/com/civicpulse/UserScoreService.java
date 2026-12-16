package com.civicpulse;

import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.*;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.slf4j.LoggerFactory;

/** Idempotent credits with a durable retry marker on the issue; works on standalone MongoDB. */
@Service
public class UserScoreService {
    private final MongoTemplate mongo;
    public UserScoreService(MongoTemplate mongo) {this.mongo=mongo;}
    public void credit(CivicIssue issue) {
        if(issue.verifiedAt!=null) award(issue,issue.reporterId,"trustScore","trustIssueIds","trustCredited");
        if(issue.status==IssueStatus.RESOLVED) award(issue,issue.fixerId,"reliabilityScore","reliabilityIssueIds","reliabilityCredited");
    }
    private void award(CivicIssue issue,String userId,String score,String ledger,String marker) {
        // The increment and deduplication ledger are one atomic user-document update.
        mongo.updateFirst(Query.query(Criteria.where("_id").is(userId).and(ledger).ne(issue.id)),
            new Update().inc(score,1L).addToSet(ledger,issue.id),User.class);
        if(!mongo.exists(Query.query(Criteria.where("_id").is(userId).and(ledger).is(issue.id)),User.class))
            throw ApiException.conflict("Score recipient is missing. The score will be retried.");
        mongo.updateFirst(Query.query(Criteria.where("_id").is(issue.id)),new Update().set(marker,true),CivicIssue.class);
    }
    @Scheduled(fixedDelayString="${app.score-retry-ms:30000}")
    public void retryPendingCredits() {
        try {
            Criteria pending=new Criteria().orOperator(
                Criteria.where("verifiedAt").ne(null).and("trustCredited").ne(true),
                Criteria.where("status").is(IssueStatus.RESOLVED).and("reliabilityCredited").ne(true));
            for(CivicIssue issue:mongo.find(new Query(pending).limit(100),CivicIssue.class)) credit(issue);
        } catch(RuntimeException e) {
            LoggerFactory.getLogger(getClass()).warn("Score reconciliation will retry",e);
        }
    }
}
