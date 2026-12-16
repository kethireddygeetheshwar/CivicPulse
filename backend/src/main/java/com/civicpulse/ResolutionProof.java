package com.civicpulse;
import java.time.Instant;
public record ResolutionProof(String fixerId, String photoUrl, String note, Instant createdAt) {}
