package com.civicpulse;
import org.springframework.data.mongodb.repository.MongoRepository;
public interface CivicIssueRepository extends MongoRepository<CivicIssue,String> {}
