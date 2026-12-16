package com.civicpulse;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.index.*;
import org.springframework.stereotype.Component;
@Component
public class MongoIndexInitializer implements ApplicationRunner {
    private final MongoTemplate mongo;
    public MongoIndexInitializer(MongoTemplate mongo) { this.mongo=mongo; }
    @Override public void run(ApplicationArguments args) {
        mongo.indexOps(CivicIssue.class).createIndex(new GeospatialIndex("location").typed(GeoSpatialIndexType.GEO_2DSPHERE));
        mongo.indexOps(CivicIssue.class).createIndex(new Index().on("ward",Sort.Direction.ASC).on("status",Sort.Direction.ASC).on("createdAt",Sort.Direction.DESC).named("ward_status_date"));
        mongo.indexOps(Upload.class).createIndex(new Index().on("url",Sort.Direction.ASC).unique());
    }
}

