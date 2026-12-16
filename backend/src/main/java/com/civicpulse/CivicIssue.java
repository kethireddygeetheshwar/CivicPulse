package com.civicpulse;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.Version;
import org.springframework.data.mongodb.core.geo.GeoJsonPoint;
import org.springframework.data.mongodb.core.mapping.Document;

@Document("issues")
public class CivicIssue {
    @Id public String id;
    @Version public Long version;
    public String title;
    public String description;
    public Category category;
    public String ward;
    public GeoJsonPoint location;
    public String beforePhotoUrl;
    public String reporterId;
    public IssueStatus status = IssueStatus.REPORTED;
    public int verificationThreshold = 3;
    public List<VerificationRecord> verifications = new ArrayList<>();
    public List<BountyContribution> contributions = new ArrayList<>();
    public List<ResolutionProof> resolutionProofs = new ArrayList<>();
    public String fixerId;
    public Review review;
    public Instant createdAt = Instant.now();
    public Instant updatedAt = createdAt;
    public Instant verifiedAt;
    public Instant claimedAt;
    public Instant resolvedAt;
    public boolean trustCredited;
    public boolean reliabilityCredited;
}
