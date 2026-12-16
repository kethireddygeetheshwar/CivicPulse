package com.civicpulse;
import java.time.Instant;
public record Review(String adminId, boolean approved, String note, Instant createdAt) {}
