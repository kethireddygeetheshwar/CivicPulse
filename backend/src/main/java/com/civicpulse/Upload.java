package com.civicpulse;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
@Document("uploads")
public class Upload {
    @Id public String id;
    public String ownerId;
    public String url;
}
