package com.civicpulse;

import java.time.Instant;
import java.util.*;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.geo.GeoJsonPoint;
import org.springframework.data.mongodb.core.query.*;
import org.springframework.stereotype.Service;

import static com.civicpulse.Contracts.*;

@Service
public class IssueWorkflowService {
    private final CivicIssueRepository issues;
    private final MongoTemplate mongo;
    private final UploadService uploads;
    private final WardRepository wards;
    private final UserScoreService scores;
    private final int threshold;
    private final double duplicateRadius;
    public IssueWorkflowService(CivicIssueRepository issues, MongoTemplate mongo, UploadService uploads,
        WardRepository wards, UserScoreService scores,
        @org.springframework.beans.factory.annotation.Value("${app.verification-threshold:3}") int threshold,
        @org.springframework.beans.factory.annotation.Value("${app.duplicate-radius-meters:50}") double duplicateRadius) {
        if(threshold<3 || !Double.isFinite(duplicateRadius) || duplicateRadius<=0) throw new IllegalArgumentException("Threshold must be >= 3 and duplicate radius positive.");
        this.issues=issues;this.mongo=mongo;this.uploads=uploads;this.wards=wards;this.scores=scores;
        this.threshold=threshold;this.duplicateRadius=duplicateRadius;
    }
    public CivicIssue get(String id) { return issues.findById(id).orElseThrow(()->new ApiException(org.springframework.http.HttpStatus.NOT_FOUND,"NOT_FOUND","CivicIssue not found.")); }
    public IssuePage list(String ward, IssueStatus status, int page, int size) {
        Query q=new Query();
        if(ward!=null && !ward.isBlank()) q.addCriteria(Criteria.where("ward").is(ward.trim()));
        if(status!=null) q.addCriteria(Criteria.where("status").is(status));
        q.with(Sort.by(Sort.Direction.DESC,"createdAt","id")).skip((long)page*size).limit(size+1);
        List<CivicIssue> rows=mongo.find(q,CivicIssue.class);
        return new IssuePage(rows.stream().limit(size).map(IssueView::from).toList(),page,size,rows.size()>size);
    }
    public List<IssueView> nearby(double longitude, double latitude, String ward, Category category) {
        if(!Double.isFinite(longitude)||!Double.isFinite(latitude)||Math.abs(longitude)>180||Math.abs(latitude)>90) throw ApiException.badRequest("Invalid coordinates.");
        Criteria c=Criteria.where("location").nearSphere(new GeoJsonPoint(longitude,latitude)).maxDistance(duplicateRadius)
            .and("ward").is(ward.trim())
            .and("status").nin(IssueStatus.RESOLVED,IssueStatus.REJECTED);
        if(category!=null) c.and("category").is(category);
        return mongo.find(new Query(c).limit(20),CivicIssue.class).stream().map(IssueView::from).toList();
    }
    public CivicIssue create(CreateIssueRequest r, User actor) {
        requireWard(r.ward().trim());
        if(!nearby(r.longitude(),r.latitude(),r.ward(),r.category()).isEmpty()) throw ApiException.conflict("An open issue in this ward/category already exists within "+duplicateRadius+" meters. Verify the existing report.");
        if(r.beforePhotoUrl()!=null && !r.beforePhotoUrl().isBlank()) uploads.requireOwned(r.beforePhotoUrl(),actor.id);
        CivicIssue i=new CivicIssue();i.title=r.title().trim();i.description=r.description().trim();i.category=r.category();
        i.ward=r.ward().trim();i.location=new GeoJsonPoint(r.longitude(),r.latitude());
        i.beforePhotoUrl=r.beforePhotoUrl();i.reporterId=actor.id;i.verificationThreshold=threshold;
        return issues.save(i);
    }
    public CivicIssue verify(String id, User actor) {
        CivicIssue i=get(id);requireStatus(i,IssueStatus.REPORTED);
        if(i.reporterId.equals(actor.id)) throw ApiException.conflict("The reporter cannot verify their own issue.");
        if(i.verifications.stream().anyMatch(v->v.userId().equals(actor.id))) throw ApiException.conflict("You already verified this issue.");
        i.verifications.add(new VerificationRecord(actor.id,Instant.now()));
        if(i.verifications.size()>=i.verificationThreshold) {i.status=IssueStatus.VERIFIED;i.verifiedAt=Instant.now();}
        return save(i);
    }
    public CivicIssue claim(String id, User actor) {
        requireRole(actor,UserRole.FIXER);CivicIssue i=get(id);requireStatus(i,IssueStatus.VERIFIED);
        if(i.reporterId.equals(actor.id)) throw ApiException.conflict("You cannot claim your own report.");
        i.fixerId=actor.id;i.status=IssueStatus.IN_PROGRESS;i.claimedAt=Instant.now();return save(i);
    }
    public CivicIssue proof(String id, ProofRequest r, User actor) {
        requireRole(actor,UserRole.FIXER);CivicIssue i=get(id);requireStatus(i,IssueStatus.IN_PROGRESS);
        if(!actor.id.equals(i.fixerId)) throw ApiException.forbidden("Only the assigned fixer can submit proof.");
        uploads.requireOwned(r.photoUrl(),actor.id);
        i.resolutionProofs.add(new ResolutionProof(actor.id,r.photoUrl(),r.note().trim(),Instant.now()));
        i.status=IssueStatus.PENDING_APPROVAL;return save(i);
    }
    public CivicIssue review(String id, ReviewRequest r, User actor) {
        requireRole(actor,UserRole.WARD_ADMIN);CivicIssue i=get(id);requireStatus(i,IssueStatus.PENDING_APPROVAL);
        if(!requireWard(i.ward).adminIds.contains(actor.id)) throw ApiException.forbidden("Only an assigned administrator can review this ward.");
        if(actor.id.equals(i.reporterId)) throw ApiException.forbidden("An administrator cannot review their own report.");
        i.review=new Review(actor.id,r.approved(),r.note().trim(),Instant.now());
        i.status=r.approved()?IssueStatus.RESOLVED:IssueStatus.REJECTED;
        if(r.approved()) i.resolvedAt=Instant.now();
        return save(i);
    }
    public CivicIssue contribute(String id, ContributionRequest r, User actor) {
        CivicIssue i=get(id);
        var prior=i.contributions.stream().filter(c->c.requestId().equals(r.requestId())).findFirst();
        if(prior.isPresent()) {
            if(!prior.get().userId().equals(actor.id)||prior.get().amountPaise()!=r.amountPaise()) throw ApiException.conflict("Request ID already used.");
            return i;
        }
        switch(i.status) {
            case REPORTED, VERIFIED, IN_PROGRESS -> { }
            case PENDING_APPROVAL, RESOLVED, REJECTED -> throw ApiException.conflict("Pledges close when proof is submitted.");
        }
        if(i.contributions.size()>=1000) throw ApiException.conflict("This issue has reached its pledge limit.");
        i.contributions.add(new BountyContribution(actor.id,r.amountPaise(),r.requestId(),Instant.now()));return save(i);
    }
    private CivicIssue save(CivicIssue i) {
        i.updatedAt=Instant.now();CivicIssue saved=issues.save(i);
        try {scores.credit(saved);} catch(RuntimeException e) {
            org.slf4j.LoggerFactory.getLogger(getClass()).warn("Issue saved; pending score credit will retry for {}",saved.id,e);
        }
        return saved;
    }
    private Ward requireWard(String id) {return wards.findById(id).orElseThrow(()->new ApiException(org.springframework.http.HttpStatus.NOT_FOUND,"WARD_NOT_FOUND","Create the ward first."));}
    private void requireStatus(CivicIssue i, IssueStatus expected) {
        if(i.status!=expected) throw ApiException.conflict("Expected "+expected+" but issue is "+i.status+".");
    }
    private void requireRole(User a, UserRole role) { if(a.role!=role) throw ApiException.forbidden("This action requires "+role+"."); }

}


