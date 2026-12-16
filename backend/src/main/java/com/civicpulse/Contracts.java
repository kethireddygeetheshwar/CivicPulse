package com.civicpulse;

import jakarta.validation.constraints.*;
import java.time.Instant;
import java.util.List;


public final class Contracts {
    private Contracts() {}
    public record WardRequest(@NotBlank @Pattern(regexp="[A-Za-z0-9 _-]{1,80}") String id,
        @NotBlank @Size(max=120) String name) {}
    public record CreateIssueRequest(
        @NotBlank @Size(min=5,max=140) String title,
        @NotBlank @Size(min=10,max=3000) String description,
        @NotNull Category category, @NotBlank @Size(max=80) String ward,
        @NotNull @DecimalMin("-180") @DecimalMax("180") Double longitude,
        @NotNull @DecimalMin("-90") @DecimalMax("90") Double latitude,
        @Size(max=200) String beforePhotoUrl) {}
    public record ContributionRequest(@Min(100) @Max(10000000) long amountPaise,
        @NotBlank @Pattern(regexp="[a-zA-Z0-9-]{16,64}") String requestId) {}
    public record ProofRequest(@NotBlank @Size(max=200) String photoUrl,
        @NotBlank @Size(min=10,max=2000) String note) {}
    public record ReviewRequest(@NotNull Boolean approved, @NotBlank @Size(min=5,max=2000) String note) {}
    public record Location(String type, List<Double> coordinates) {}
    public record IssueView(String id, Long version, String title, String description, Category category,
        String ward, Location location, String beforePhotoUrl, String reporterId, IssueStatus status,
        int verificationThreshold, List<VerificationRecord> verifications, List<BountyContribution> contributions,
        long bountyTotalPaise, List<ResolutionProof> resolutionProofs, String fixerId, Review review,
        Instant createdAt, Instant updatedAt, Instant verifiedAt, Instant claimedAt, Instant resolvedAt) {
        static IssueView from(CivicIssue i) {
            return new IssueView(i.id,i.version,i.title,i.description,i.category,i.ward,
                new Location("Point",List.of(i.location.getX(),i.location.getY())),i.beforePhotoUrl,
                i.reporterId,i.status,i.verificationThreshold,List.copyOf(i.verifications),
                List.copyOf(i.contributions),i.contributions.stream().mapToLong(BountyContribution::amountPaise).sum(),
                List.copyOf(i.resolutionProofs),i.fixerId,i.review,i.createdAt,i.updatedAt,i.verifiedAt,i.claimedAt,i.resolvedAt);
        }
    }
    public record IssuePage(List<IssueView> items, int page, int size, boolean hasNext) {}
    public record HeatCell(String ward, double longitude, double latitude, long count) {}
    public record ApiError(String code, String message) {}
}

