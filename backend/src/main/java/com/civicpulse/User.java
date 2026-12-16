package com.civicpulse;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
@Document("users")
public class User {
    @Id public String id;
    public UserRole role;
    public long trustScore;
    public long reliabilityScore;
}
