package com.civicpulse;
import java.time.Instant;
public record VerificationRecord(String userId, Instant createdAt) {}
