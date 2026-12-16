package com.civicpulse;
import java.time.Instant;
public record BountyContribution(String userId, long amountPaise, String requestId, Instant createdAt) {}
