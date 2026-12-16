package com.civicpulse;
import java.util.List;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
@Document("wards")
public class Ward {
    @Id public String id;
    public String name;
    public List<String> adminIds = List.of();
}
