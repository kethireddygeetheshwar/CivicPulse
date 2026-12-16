package com.civicpulse;

import java.util.*;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;
import org.springframework.data.domain.PageRequest;
import static com.civicpulse.Contracts.*;

@RestController @RequestMapping("/api")
public class WardController {
    private final WardRepository wards;
    private final WardMetricsService metrics;
    private final ActorContext actors;
    private final UserRepository users;
    public WardController(WardRepository wards,WardMetricsService metrics,ActorContext actors,UserRepository users) {
        this.wards=wards;this.metrics=metrics;this.actors=actors;this.users=users;
    }
    @GetMapping("/wards") public List<Ward> list() {return wards.findAll(PageRequest.of(0,1000)).getContent();}
    @PostMapping("/wards") @ResponseStatus(org.springframework.http.HttpStatus.CREATED)
    public Ward create(@Valid @RequestBody WardRequest r,HttpServletRequest request) {
        User actor=actors.current(request);
        if(actor.role!=UserRole.WARD_ADMIN) throw ApiException.forbidden("Only WARD_ADMIN can create wards.");
        Ward ward=new Ward();ward.id=r.id().trim();ward.name=r.name().trim();ward.adminIds=List.of(actor.id);
        return wards.insert(ward);
    }
    @GetMapping("/wards/{id}/metrics") public WardMetricsService.WardMetrics metrics(@PathVariable String id) {return metrics.metrics(id);}
    @GetMapping("/heatmap") public List<HeatCell> heatmap(@RequestParam(required=false) String ward) {return metrics.heatmap(ward);}
    @GetMapping("/users/me") public User me(HttpServletRequest request) {return actors.current(request);}
    @GetMapping("/users/{id}") public User user(@PathVariable String id) {return users.findById(id).orElseThrow(()->new ApiException(org.springframework.http.HttpStatus.NOT_FOUND,"USER_NOT_FOUND","User not found."));}
    @GetMapping("/health") public Map<String,String> health() {return Map.of("status","UP");}
    @GetMapping("/meta") public Map<String,Object> meta(
        @org.springframework.beans.factory.annotation.Value("${app.verification-threshold:3}") int threshold,
        @org.springframework.beans.factory.annotation.Value("${app.duplicate-radius-meters:50}") double radius) {
        return Map.of("statuses",IssueStatus.values(),"categories",Category.values(),"roles",UserRole.values(),"verificationThreshold",threshold,"duplicateRadiusMeters",radius,"currency","INR");
    }
}
