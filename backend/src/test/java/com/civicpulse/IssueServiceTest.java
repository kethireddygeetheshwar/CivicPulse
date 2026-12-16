package com.civicpulse;

import java.util.Optional;
import java.util.stream.Stream;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.data.mongodb.core.MongoTemplate;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import static com.civicpulse.Contracts.*;

class IssueServiceTest {
    CivicIssueRepository repository; UploadService uploads; IssueWorkflowService service; CivicIssue issue;
    @BeforeEach void setup() {
        repository=mock(CivicIssueRepository.class);uploads=mock(UploadService.class);
        WardRepository wards=mock(WardRepository.class); Ward ward=new Ward();ward.id="Ward 01";ward.adminIds=java.util.List.of("admin");when(wards.findById("Ward 01")).thenReturn(Optional.of(ward)); service=new IssueWorkflowService(repository,mock(MongoTemplate.class),uploads,wards,mock(UserScoreService.class),3,50);
        issue=new CivicIssue();issue.id="issue";issue.reporterId="reporter";issue.ward="Ward 01";
        when(repository.findById("issue")).thenReturn(Optional.of(issue));
        when(repository.save(any())).thenAnswer(inv->inv.getArgument(0));
    }
    User actor(String id,UserRole role) {User a=new User();a.id=id;a.role=role;return a;}
    @Test void fullApprovedLifecycle() {
        service.verify("issue",actor("a",UserRole.CITIZEN));assertThat(issue.status).isEqualTo(IssueStatus.REPORTED);
        service.verify("issue",actor("b",UserRole.CITIZEN));assertThat(issue.status).isEqualTo(IssueStatus.REPORTED);
        service.verify("issue",actor("c",UserRole.CITIZEN));assertThat(issue.status).isEqualTo(IssueStatus.VERIFIED);
        service.claim("issue",actor("fixer",UserRole.FIXER));assertThat(issue.status).isEqualTo(IssueStatus.IN_PROGRESS);
        service.proof("issue",new ProofRequest("/uploads/photo.png","Replaced the broken light"),actor("fixer",UserRole.FIXER));
        verify(uploads).requireOwned("/uploads/photo.png","fixer");assertThat(issue.status).isEqualTo(IssueStatus.PENDING_APPROVAL);
        service.review("issue",new ReviewRequest(true,"Inspected on site"),actor("admin",UserRole.WARD_ADMIN));
        assertThat(issue.status).isEqualTo(IssueStatus.RESOLVED);assertThat(issue.review.approved()).isTrue();
    }
    @Test void rejectionIsTerminal() {
        issue.status=IssueStatus.PENDING_APPROVAL;
        service.review("issue",new ReviewRequest(false,"Repair is incomplete"),actor("admin",UserRole.WARD_ADMIN));
        assertThat(issue.status).isEqualTo(IssueStatus.REJECTED);
        assertThatThrownBy(()->service.claim("issue",actor("f",UserRole.FIXER))).isInstanceOf(ApiException.class);
    }
    @Test void distinctVerifiersAndNoSelfVerification() {
        assertThatThrownBy(()->service.verify("issue",actor("reporter",UserRole.CITIZEN))).isInstanceOf(ApiException.class);
        service.verify("issue",actor("a",UserRole.CITIZEN));
        assertThatThrownBy(()->service.verify("issue",actor("a",UserRole.CITIZEN))).isInstanceOf(ApiException.class);
        assertThat(issue.verifications).hasSize(1);
    }
    record Transition(IssueStatus from,String action,IssueStatus expected) {}
    static Stream<Transition> invalidTransitions() {
        return Stream.of(IssueStatus.values()).flatMap(s->Stream.of(
            new Transition(s,"verify",IssueStatus.REPORTED),new Transition(s,"claim",IssueStatus.VERIFIED),
            new Transition(s,"proof",IssueStatus.IN_PROGRESS),new Transition(s,"review",IssueStatus.PENDING_APPROVAL)))
            .filter(t->t.from()!=t.expected());
    }
    @ParameterizedTest @MethodSource("invalidTransitions") void rejectsEveryInvalidTransition(Transition t) {
        issue.status=t.from();issue.fixerId="fixer";
        assertThatThrownBy(()-> {
            switch(t.action()) {
                case "verify" -> service.verify("issue",actor("a",UserRole.CITIZEN));
                case "claim" -> service.claim("issue",actor("fixer",UserRole.FIXER));
                case "proof" -> service.proof("issue",new ProofRequest("/uploads/x.png","Complete repair"),actor("fixer",UserRole.FIXER));
                case "review" -> service.review("issue",new ReviewRequest(true,"Looks good"),actor("admin",UserRole.WARD_ADMIN));
                default -> throw new AssertionError();
            }
        }).isInstanceOfSatisfying(ApiException.class,e->assertThat(e.status.value()).isEqualTo(409));
        verify(repository,never()).save(any());
    }
    @Test void permissionsAndAssignedFixerAreEnforced() {
        issue.status=IssueStatus.VERIFIED;
        assertThatThrownBy(()->service.claim("issue",actor("citizen",UserRole.CITIZEN))).isInstanceOf(ApiException.class);
        User outsider=actor("outsider",UserRole.CITIZEN);
        assertThatThrownBy(()->service.claim("issue",outsider)).isInstanceOf(ApiException.class);
        issue.status=IssueStatus.IN_PROGRESS;issue.fixerId="fixer";
        assertThatThrownBy(()->service.proof("issue",new ProofRequest("/uploads/x.png","Repair done"),actor("other",UserRole.FIXER))).isInstanceOf(ApiException.class);
        issue.status=IssueStatus.PENDING_APPROVAL;
        assertThatThrownBy(()->service.review("issue",new ReviewRequest(true,"Approved"),actor("fixer",UserRole.FIXER))).isInstanceOf(ApiException.class);
        User admin=actor("other-admin",UserRole.WARD_ADMIN);
        assertThatThrownBy(()->service.review("issue",new ReviewRequest(true,"Approved"),admin)).isInstanceOf(ApiException.class);
    }
    @Test void pledgeRetriesAreIdempotentAndClosedStatesRejectNewPledges() {
        var request=new ContributionRequest(10000,"abcdefghijklmnop");var citizen=actor("a",UserRole.CITIZEN);
        service.contribute("issue",request,citizen);service.contribute("issue",request,citizen);
        assertThat(issue.contributions).hasSize(1);
        assertThatThrownBy(()->service.contribute("issue",new ContributionRequest(20000,request.requestId()),citizen)).isInstanceOf(ApiException.class);
        issue.status=IssueStatus.PENDING_APPROVAL;
        assertThatThrownBy(()->service.contribute("issue",new ContributionRequest(20000,"other-request-id-0001"),citizen)).isInstanceOf(ApiException.class);
    }
}

