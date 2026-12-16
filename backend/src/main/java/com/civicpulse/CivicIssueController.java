package com.civicpulse;

import jakarta.servlet.http.HttpServletRequest;
import java.util.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import static com.civicpulse.Contracts.*;

@RestController @RequestMapping("/api") @Validated
public class CivicIssueController {
    private final IssueWorkflowService service;private final ActorContext auth;
    public CivicIssueController(IssueWorkflowService service,ActorContext auth) {this.service=service;this.auth=auth;}
    @GetMapping("/issues") public IssuePage list(@RequestParam(required=false) String ward,@RequestParam(required=false) IssueStatus status,
        @RequestParam(defaultValue="0") @Min(0) @Max(10000) int page,@RequestParam(defaultValue="20") @Min(1) @Max(100) int size) {return service.list(ward,status,page,size);}
    @GetMapping("/issues/nearby") public List<IssueView> nearby(
        @RequestParam @DecimalMin("-180") @DecimalMax("180") double longitude,
        @RequestParam @DecimalMin("-90") @DecimalMax("90") double latitude,
        @RequestParam @NotBlank @Size(max=80) String ward,
        @RequestParam Category category) {return service.nearby(longitude,latitude,ward,category);}
    @GetMapping("/issues/{id}") public IssueView get(@PathVariable String id) {return IssueView.from(service.get(id));}
    @PostMapping("/issues") @ResponseStatus(org.springframework.http.HttpStatus.CREATED)
    public IssueView create(@Valid @RequestBody CreateIssueRequest r,HttpServletRequest p) {return IssueView.from(service.create(r,auth.current(p)));}
    @PostMapping("/issues/{id}/verify") public IssueView verify(@PathVariable String id,HttpServletRequest p) {return IssueView.from(service.verify(id,auth.current(p)));}
    @PostMapping("/issues/{id}/claim") public IssueView claim(@PathVariable String id,HttpServletRequest p) {return IssueView.from(service.claim(id,auth.current(p)));}
    @PostMapping("/issues/{id}/proof") public IssueView proof(@PathVariable String id,@Valid @RequestBody ProofRequest r,HttpServletRequest p) {return IssueView.from(service.proof(id,r,auth.current(p)));}
    @PostMapping("/issues/{id}/review") public IssueView review(@PathVariable String id,@Valid @RequestBody ReviewRequest r,HttpServletRequest p) {return IssueView.from(service.review(id,r,auth.current(p)));}
    @PostMapping("/issues/{id}/contributions") public IssueView contribute(@PathVariable String id,@Valid @RequestBody ContributionRequest r,HttpServletRequest p) {return IssueView.from(service.contribute(id,r,auth.current(p)));}
}

