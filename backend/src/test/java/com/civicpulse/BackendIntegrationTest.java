package com.civicpulse;

import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIf;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.geo.GeoJsonPoint;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.MongoDBContainer;
import org.testcontainers.DockerClientFactory;
import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static com.civicpulse.Contracts.*;

@SpringBootTest @AutoConfigureMockMvc @EnabledIf("databaseAvailable")
class BackendIntegrationTest {
    static MongoDBContainer container=new MongoDBContainer("mongo:7.0");
    static boolean databaseAvailable() {return System.getenv("TEST_MONGODB_URI")!=null||DockerClientFactory.instance().isDockerAvailable();}
    @DynamicPropertySource static void properties(DynamicPropertyRegistry r) {
        String uri=System.getenv("TEST_MONGODB_URI");if(uri==null){container.start();uri=container.getReplicaSetUrl();}
        final String database=uri;r.add("spring.data.mongodb.uri",()->database);r.add("app.upload.dir",()->"target/test-uploads");
        r.add("app.score-retry-ms",()->3600000);
    }
    @Autowired CivicIssueRepository issues;@Autowired UserRepository users;@Autowired WardRepository wards;
    @Autowired IssueWorkflowService workflow;@Autowired WardMetricsService metrics;@Autowired UserScoreService scores;
    @Autowired MongoTemplate mongo;@Autowired MockMvc mvc;@Autowired com.fasterxml.jackson.databind.ObjectMapper json;
    @BeforeEach void clean() {
        issues.deleteAll();users.deleteAll();wards.deleteAll();mongo.remove(new org.springframework.data.mongodb.core.query.Query(),Upload.class);
        Ward ward=new Ward();ward.id="Ward 01";ward.name="Central";ward.adminIds=List.of("admin");wards.insert(ward);
        Ward other=new Ward();other.id="Ward 02";other.name="North";other.adminIds=List.of("other-admin");wards.insert(other);
    }
    String send(String path,String id,UserRole role,Object body,int expected) throws Exception {
        var request=org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post(path)
            .header("X-User-Id",id).header("X-User-Role",role.name());
        if(body!=null)request.contentType("application/json").content(json.writeValueAsString(body));
        return mvc.perform(request).andExpect(status().is(expected)).andReturn().getResponse().getContentAsString();
    }
    CivicIssue insert(String ward,double lng,Category category,IssueStatus status) {
        CivicIssue i=new CivicIssue();i.title="Broken streetlight";i.description="Streetlight needs repair";i.ward=ward;
        i.location=new GeoJsonPoint(lng,12.97);i.category=category;i.reporterId="reporter";i.status=status;return issues.save(i);
    }
    @Test void headerErrorsValidationAndWardCreation() throws Exception {
        mvc.perform(post("/api/issues").contentType("application/json").content(json.writeValueAsString(
            new CreateIssueRequest("Broken light","The light is broken",Category.LIGHTING,"Ward 01",77.59,12.97,null))))
            .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value("MISSING_ACTOR"));
        mvc.perform(get("/api/users/me").header("X-User-Id","test").header("X-User-Role","ROOT"))
            .andExpect(status().isBadRequest());
        mvc.perform(get("/api/users/me").header("X-User-Id","test").header("X-User-Role","CITIZEN")).andExpect(status().isOk());
        mvc.perform(get("/api/users/me").header("X-User-Id","test").header("X-User-Role","FIXER")).andExpect(status().isForbidden());
        send("/api/wards","citizen",UserRole.CITIZEN,new WardRequest("Ward 03","South"),403);
        send("/api/wards","admin",UserRole.WARD_ADMIN,new WardRequest("Ward 03","South"),201);
        send("/api/wards","admin",UserRole.WARD_ADMIN,new WardRequest("Ward 03","South"),409);
        send("/api/issues","citizen",UserRole.CITIZEN,java.util.Map.of(),400);
        mvc.perform(get("/api/issues/nearby")).andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("BAD_REQUEST"));
    }
    @Test void sameWardAndCategoryFiftyMeterCheckAndGeoJsonContract() throws Exception {
        CivicIssue near=insert("Ward 01",77.59,Category.LIGHTING,IssueStatus.REPORTED);
        insert("Ward 02",77.59,Category.LIGHTING,IssueStatus.REPORTED);
        insert("Ward 01",77.59,Category.WATER,IssueStatus.REPORTED);
        insert("Ward 01",77.592,Category.LIGHTING,IssueStatus.REPORTED);
        insert("Ward 01",77.59,Category.LIGHTING,IssueStatus.RESOLVED);
        assertThat(workflow.nearby(77.5901,12.97,"Ward 01",Category.LIGHTING)).extracting(IssueView::id).containsExactly(near.id);
        send("/api/issues","reporter",UserRole.CITIZEN,new CreateIssueRequest("Another light","Same issue reported",Category.LIGHTING,"Ward 01",77.5901,12.97,null),409);
        mvc.perform(get("/api/issues/"+near.id)).andExpect(status().isOk()).andExpect(jsonPath("$.location.type").value("Point"))
            .andExpect(jsonPath("$.location.coordinates[0]").value(77.59)).andExpect(jsonPath("$.verificationThreshold").value(3));
        assertThat(mongo.getCollection("issues").listIndexes().into(new java.util.ArrayList<>()).toString()).contains("2dsphere");
    }
    @Test void completeWorkflowWithUploadsScoresAndRetries() throws Exception {
        String created=send("/api/issues","reporter",UserRole.CITIZEN,new CreateIssueRequest("Broken light","Streetlight is broken",Category.LIGHTING,"Ward 01",77.59,12.97,null),201);
        String id=json.readTree(created).get("id").asText();
        send("/api/issues/"+id+"/verify","reporter",UserRole.CITIZEN,null,409);
        send("/api/issues/"+id+"/claim","fixer",UserRole.FIXER,null,409);
        for(int n=1;n<=3;n++) send("/api/issues/"+id+"/verify","neighbor"+n,UserRole.CITIZEN,null,200);
        send("/api/issues/"+id+"/verify","neighbor3",UserRole.CITIZEN,null,409);
        assertThat(users.findById("reporter").orElseThrow().trustScore).isEqualTo(1);
        var pledge=new ContributionRequest(25000,"pledge-request-0001");
        send("/api/issues/"+id+"/contributions","reporter",UserRole.CITIZEN,pledge,200);
        send("/api/issues/"+id+"/contributions","reporter",UserRole.CITIZEN,pledge,200);
        assertThat(issues.findById(id).orElseThrow().contributions).hasSize(1);
        send("/api/issues/"+id+"/claim","reporter",UserRole.CITIZEN,null,403);
        send("/api/issues/"+id+"/claim","fixer",UserRole.FIXER,null,200);
        send("/api/issues/"+id+"/claim","second-fixer",UserRole.FIXER,null,409);
        var bytes=new java.io.ByteArrayOutputStream();
        javax.imageio.ImageIO.write(new java.awt.image.BufferedImage(4,4,java.awt.image.BufferedImage.TYPE_INT_RGB),"png",bytes);
        String uploaded=mvc.perform(multipart("/api/uploads").file(new org.springframework.mock.web.MockMultipartFile("file","after.png","image/png",bytes.toByteArray()))
            .header("X-User-Id","fixer").header("X-User-Role","FIXER")).andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        String url=json.readTree(uploaded).get("url").asText();mvc.perform(get(url)).andExpect(status().isOk()).andExpect(content().contentType("image/png"));
        send("/api/issues/"+id+"/proof","second-fixer",UserRole.FIXER,new ProofRequest(url,"The repair is complete"),403);
        send("/api/issues/"+id+"/proof","fixer",UserRole.FIXER,new ProofRequest("/uploads/fake.png","The repair is complete"),400);
        send("/api/issues/"+id+"/proof","fixer",UserRole.FIXER,new ProofRequest(url,"The repair is complete"),200);
        send("/api/issues/"+id+"/review","other-admin",UserRole.WARD_ADMIN,new ReviewRequest(true,"Looks repaired"),403);
        send("/api/issues/"+id+"/review","admin",UserRole.WARD_ADMIN,java.util.Map.of("note","Missing decision"),400);
        send("/api/issues/"+id+"/review","admin",UserRole.WARD_ADMIN,new ReviewRequest(true,"Looks repaired"),200);
        send("/api/issues/"+id+"/review","admin",UserRole.WARD_ADMIN,new ReviewRequest(true,"Looks repaired"),409);
        CivicIssue issue=issues.findById(id).orElseThrow();scores.credit(issue);scores.credit(issue);
        assertThat(users.findById("fixer").orElseThrow().reliabilityScore).isEqualTo(1);
        assertThat(users.findById("reporter").orElseThrow().trustScore).isEqualTo(1);
        assertThat(issue.resolvedAt).isNotNull();assertThat(metrics.metrics("Ward 01").totalMicroBountiesPaise()).isEqualTo(25000);
    }
    @Test void aggregationCountsMoneyHeatmapAndAverageSla() {
        CivicIssue resolved=insert("Ward 01",77.59,Category.LIGHTING,IssueStatus.RESOLVED);
        resolved.createdAt=Instant.parse("2026-01-01T00:00:00Z");resolved.resolvedAt=resolved.createdAt.plusSeconds(7200);
        resolved.contributions.add(new BountyContribution("a",500,"request0000000001",Instant.now()));issues.save(resolved);
        CivicIssue second=insert("Ward 01",77.59,Category.WATER,IssueStatus.RESOLVED);
        second.createdAt=resolved.createdAt;second.resolvedAt=second.createdAt.plusSeconds(14400);issues.save(second);
        CivicIssue open=insert("Ward 01",77.59,Category.WATER,IssueStatus.REPORTED);
        open.contributions.add(new BountyContribution("a",700,"request0000000002",Instant.now()));issues.save(open);
        insert("Ward 01",77.59,Category.ROADS,IssueStatus.REJECTED);
        var result=metrics.metrics("Ward 01");assertThat(result.openCount()).isEqualTo(1);assertThat(result.resolvedCount()).isEqualTo(2);
        assertThat(result.rejectedCount()).isEqualTo(1);assertThat(result.totalMicroBountiesPaise()).isEqualTo(1200);
        assertThat(result.averageSlaTurnaroundHours()).isEqualTo(3);assertThat(result.heatmap()).hasSize(1);
        assertThat(result.heatmap().getFirst().longitude()).isEqualTo(77.59);
        assertThat(metrics.metrics("Ward 02").averageSlaTurnaroundHours()).isNull();
    }
    @Test void staleWritesFailAndInterruptedCreditsRecover() {
        CivicIssue issue=insert("Ward 01",77.59,Category.WATER,IssueStatus.REPORTED);
        CivicIssue stale=issues.findById(issue.id).orElseThrow();issue.status=IssueStatus.VERIFIED;issue.verifiedAt=Instant.now();issues.save(issue);
        assertThatThrownBy(()->issues.save(stale)).isInstanceOf(OptimisticLockingFailureException.class);
        User reporter=new User();reporter.id="reporter";reporter.role=UserRole.CITIZEN;users.save(reporter);
        scores.retryPendingCredits();scores.retryPendingCredits();
        assertThat(users.findById("reporter").orElseThrow().trustScore).isEqualTo(1);
        assertThat(issues.findById(issue.id).orElseThrow().trustCredited).isTrue();
    }
}

