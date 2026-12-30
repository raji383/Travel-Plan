package travel_plan.feedback.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.web.server.ResponseStatusException;

import travel_plan.feedback.client.TravelServiceClient;
import travel_plan.feedback.client.dto.SubscriptionSnapshot;
import travel_plan.feedback.client.dto.TravelSnapshot;
import travel_plan.feedback.client.dto.ManagerTravelSummary;
import travel_plan.feedback.dto.request.CreateFeedbackRequest;
import travel_plan.feedback.model.Feedback;
import travel_plan.feedback.repository.FeedbackRepository;

@ExtendWith(MockitoExtension.class)
class FeedbackServiceTest {

    private static final UUID TRAVEL_ID = UUID.randomUUID();
    private static final UUID SUBSCRIPTION_ID = UUID.randomUUID();
    private static final String USER_ID = "traveler-123";

    @Mock private FeedbackRepository feedbackRepository;
    @Mock private TravelServiceClient travelServiceClient;
    @Mock private FeedbackPersistenceService feedbackPersistenceService;

    @Spy private Clock clock = Clock.fixed(Instant.parse("2025-06-15T12:00:00Z"), ZoneOffset.UTC);
    @InjectMocks private FeedbackService service;
    private UsernamePasswordAuthenticationToken authentication;

    @BeforeEach
    void setUp() {
        authentication = new UsernamePasswordAuthenticationToken(USER_ID, "",
                List.of(new SimpleGrantedAuthority("ROLE_TRAVELER")));
    }

    @Test
    void publicManagerRatingsReturnsEmptyAverageWhenManagerHasNoRatings() {
        UUID managerId = UUID.randomUUID();
        UUID managedTravelId = UUID.randomUUID();
        when(travelServiceClient.getManagerTravelIds(managerId.toString())).thenReturn(List.of(managedTravelId));
        when(feedbackRepository.getRatingAggregate(List.of(managedTravelId)))
                .thenReturn(List.<Object[]>of(new Object[] { null, 0L }));
        when(feedbackRepository.findAllByTravelIdInOrderByCreatedAtDesc(eq(List.of(managedTravelId)),
                any(Pageable.class))).thenReturn(new PageImpl<>(List.of()));
        when(travelServiceClient.getTravelSummaries(List.of(managedTravelId)))
                .thenReturn(List.of(new ManagerTravelSummary(managedTravelId, "Atlas trip")));

        var result = service.getPublicManagerRatings(managerId, 0, 10);

        assertThat(result.average()).isNull();
        assertThat(result.count()).isZero();
        assertThat(result.ratings()).isEmpty();
    }

    @Test
    void publicManagerRatingsReturnsAggregateAndAnonymousRatings() {
        UUID managerId = UUID.randomUUID();
        UUID managedTravelId = UUID.randomUUID();
        Feedback feedback = feedback(managedTravelId, "A lovely trip");
        feedback.setCreatedAt(Instant.parse("2026-01-02T03:04:05Z"));
        when(travelServiceClient.getManagerTravelIds(managerId.toString())).thenReturn(List.of(managedTravelId));
        when(feedbackRepository.getRatingAggregate(List.of(managedTravelId)))
                .thenReturn(List.<Object[]>of(new Object[] { 4.5, 2L }));
        when(feedbackRepository.findAllByTravelIdInOrderByCreatedAtDesc(eq(List.of(managedTravelId)),
                any(Pageable.class))).thenReturn(new PageImpl<>(List.of(feedback)));
        when(travelServiceClient.getTravelSummaries(List.of(managedTravelId)))
                .thenReturn(List.of(new ManagerTravelSummary(managedTravelId, "Atlas trip")));

        var result = service.getPublicManagerRatings(managerId, 0, 10);

        assertThat(result.average()).isEqualTo(4.5);
        assertThat(result.count()).isEqualTo(2);
        assertThat(result.ratings()).hasSize(1);
        assertThat(result.ratings().get(0).travelTitle()).isEqualTo("Atlas trip");
        assertThat(result.ratings().get(0).comment()).isEqualTo("A lovely trip");
        assertThat(result.ratings().get(0).date()).isEqualTo(Instant.parse("2026-01-02T03:04:05Z"));
    }

    @Test
    void createSavesFeedbackForCompletedConfirmedSubscription() {
        stubEligibleSubscription("CONFIRMED", USER_ID, LocalDate.of(2025, 6, 14), "COMPLETED");
        when(feedbackRepository.existsBySubscriptionId(SUBSCRIPTION_ID)).thenReturn(false);
        when(feedbackPersistenceService.createWithEvent(any(Feedback.class)))
                .thenAnswer(invocation -> {
                    Feedback feedback = invocation.getArgument(0);
                    feedback.setId(UUID.randomUUID());
                    return feedback;
                });

        var result = service.create(TRAVEL_ID, new CreateFeedbackRequest(SUBSCRIPTION_ID, 5, "Great trip"), authentication);

        assertThat(result.travelId()).isEqualTo(TRAVEL_ID);
        assertThat(result.subscriptionId()).isEqualTo(SUBSCRIPTION_ID);
        assertThat(result.travelerId()).isEqualTo(USER_ID);
        assertThat(result.rating()).isEqualTo(5);
        assertThat(result.comment()).isEqualTo("Great trip");
    }

    @Test
    void createRejectsUnconfirmedSubscription() {
        when(travelServiceClient.getSubscription(SUBSCRIPTION_ID, USER_ID, "TRAVELER"))
                .thenReturn(subscription("PENDING", USER_ID));

        assertThatThrownBy(() -> service.create(TRAVEL_ID,
                new CreateFeedbackRequest(SUBSCRIPTION_ID, 4, null), authentication))
                .isInstanceOf(ResponseStatusException.class)
                .extracting("statusCode").isEqualTo(org.springframework.http.HttpStatus.BAD_REQUEST);
        verify(travelServiceClient, never()).getTravel(any(), any(), any());
        verify(feedbackRepository, never()).save(any());
    }

    @Test
    void createRejectsFeedbackBeforeTravelEnds() {
        stubEligibleSubscription("CONFIRMED", USER_ID, LocalDate.of(2025, 6, 15), "ACTIVE");

        assertThatThrownBy(() -> service.create(TRAVEL_ID,
                new CreateFeedbackRequest(SUBSCRIPTION_ID, 4, null), authentication))
                .isInstanceOf(ResponseStatusException.class)
                .extracting("statusCode").isEqualTo(org.springframework.http.HttpStatus.BAD_REQUEST);
        verify(feedbackRepository, never()).save(any());
    }

    @Test
    void createRejectsAnotherUsersSubscription() {
        when(travelServiceClient.getSubscription(SUBSCRIPTION_ID, USER_ID, "TRAVELER"))
                .thenReturn(subscription("CONFIRMED", "another-traveler"));

        assertThatThrownBy(() -> service.create(TRAVEL_ID,
                new CreateFeedbackRequest(SUBSCRIPTION_ID, 4, null), authentication))
                .isInstanceOf(ResponseStatusException.class)
                .extracting("statusCode").isEqualTo(org.springframework.http.HttpStatus.FORBIDDEN);
        verify(travelServiceClient, never()).getTravel(any(), any(), any());
        verify(feedbackRepository, never()).save(any());
    }

    @Test
    void createRejectsCancelledTravel() {
        stubEligibleSubscription("CONFIRMED", USER_ID, LocalDate.of(2025, 6, 14), "CANCELLED");

        assertThatThrownBy(() -> service.create(TRAVEL_ID,
                new CreateFeedbackRequest(SUBSCRIPTION_ID, 4, null), authentication))
                .isInstanceOf(ResponseStatusException.class)
                .extracting("statusCode").isEqualTo(org.springframework.http.HttpStatus.BAD_REQUEST);
        verify(feedbackRepository, never()).save(any());
    }

    @Test
    void createRejectsMismatchedTravelId() {
        UUID requestedTravelId = UUID.randomUUID();
        when(travelServiceClient.getSubscription(SUBSCRIPTION_ID, USER_ID, "TRAVELER"))
                .thenReturn(subscription("CONFIRMED", USER_ID));

        assertThatThrownBy(() -> service.create(requestedTravelId,
                new CreateFeedbackRequest(SUBSCRIPTION_ID, 4, null), authentication))
                .isInstanceOf(ResponseStatusException.class)
                .extracting("statusCode").isEqualTo(org.springframework.http.HttpStatus.BAD_REQUEST);
        verify(travelServiceClient, never()).getTravel(any(), any(), any());
        verify(feedbackRepository, never()).save(any());
    }

    @Test
    void createRejectsDuplicateFeedback() {
        stubEligibleSubscription("CONFIRMED", USER_ID, LocalDate.of(2025, 6, 14), "COMPLETED");
        when(feedbackRepository.existsBySubscriptionId(SUBSCRIPTION_ID)).thenReturn(true);

        assertThatThrownBy(() -> service.create(TRAVEL_ID,
                new CreateFeedbackRequest(SUBSCRIPTION_ID, 4, null), authentication))
                .isInstanceOf(ResponseStatusException.class)
                .extracting("statusCode").isEqualTo(org.springframework.http.HttpStatus.CONFLICT);
        verify(feedbackRepository, never()).save(any());
    }

    @Test
    void getMyFeedbackReturnsTravelerFeedback() {
        var feedback = new Feedback();
        feedback.setId(UUID.randomUUID());
        feedback.setTravelId(TRAVEL_ID);
        feedback.setSubscriptionId(SUBSCRIPTION_ID);
        feedback.setTravelerId(USER_ID);
        feedback.setRating(5);
        feedback.setComment("Great trip");

        when(feedbackRepository.findAllByTravelerIdOrderByCreatedAtDesc(USER_ID))
                .thenReturn(List.of(feedback));

        var result = service.getMyFeedback(authentication);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).travelId()).isEqualTo(TRAVEL_ID);
        assertThat(result.get(0).travelerId()).isEqualTo(USER_ID);
        assertThat(result.get(0).rating()).isEqualTo(5);
        assertThat(result.get(0).comment()).isEqualTo("Great trip");
    }

    @Test
    void getMyFeedbackReturnsEmptyWhenNoFeedback() {
        when(feedbackRepository.findAllByTravelerIdOrderByCreatedAtDesc(USER_ID))
                .thenReturn(List.of());

        var result = service.getMyFeedback(authentication);

        assertThat(result).isEmpty();
    }

    @Test
    void getTravelFeedbackReturnsTravelFeedback() {
        var feedback = new Feedback();
        feedback.setId(UUID.randomUUID());
        feedback.setTravelId(TRAVEL_ID);
        feedback.setSubscriptionId(SUBSCRIPTION_ID);
        feedback.setTravelerId(USER_ID);
        feedback.setRating(4);
        feedback.setComment("Good");

        when(travelServiceClient.getTravel(TRAVEL_ID, USER_ID, "TRAVELER"))
                .thenReturn(new TravelSnapshot(TRAVEL_ID, "Trip", null, null, "COMPLETED", "organizer"));
        when(feedbackRepository.findAllByTravelIdAndTravelerId(TRAVEL_ID, USER_ID))
                .thenReturn(List.of(feedback));

        var result = service.getTravelFeedback(TRAVEL_ID, authentication);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).travelId()).isEqualTo(TRAVEL_ID);
        assertThat(result.get(0).rating()).isEqualTo(4);
    }

    @Test
    void getTravelFeedbackReturnsEmptyWhenNoFeedback() {
        when(travelServiceClient.getTravel(TRAVEL_ID, USER_ID, "TRAVELER"))
                .thenReturn(new TravelSnapshot(TRAVEL_ID, "Trip", null, null, "COMPLETED", "organizer"));
        when(feedbackRepository.findAllByTravelIdAndTravelerId(TRAVEL_ID, USER_ID))
                .thenReturn(List.of());

        var result = service.getTravelFeedback(TRAVEL_ID, authentication);

        assertThat(result).isEmpty();
    }

    @Test
    void createRejectsWhenNoRoleAuthority() {
        var noRoleAuth = new UsernamePasswordAuthenticationToken(USER_ID, "",
                List.of(new SimpleGrantedAuthority("SCOPE_read")));

        assertThatThrownBy(() -> service.create(TRAVEL_ID,
                new CreateFeedbackRequest(SUBSCRIPTION_ID, 4, "Good trip"), noRoleAuth))
                .isInstanceOf(ResponseStatusException.class)
                .extracting("statusCode").isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    void getManagerFeedbackReturnsOnlyFeedbackForOwnedTravels() {
        var managerAuth = authFor("manager-1", "ROLE_TRAVEL_MANAGER");
        var feedback = feedback(TRAVEL_ID, "manager-review");
        when(travelServiceClient.getManagerTravelIds("manager-1"))
                .thenReturn(List.of(TRAVEL_ID));
        when(feedbackRepository.findAllByTravelIdInOrderByCreatedAtDesc(List.of(TRAVEL_ID)))
                .thenReturn(List.of(feedback));

        var result = service.getManagerFeedback(managerAuth);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).comment()).isEqualTo("manager-review");
        verify(feedbackRepository).findAllByTravelIdInOrderByCreatedAtDesc(List.of(TRAVEL_ID));
    }

    @Test
    void getManagerFeedbackReturnsEmptyWhenManagerOwnsNoTravels() {
        var managerAuth = authFor("manager-1", "ROLE_TRAVEL_MANAGER");
        when(travelServiceClient.getManagerTravelIds("manager-1"))
                .thenReturn(List.of());

        var result = service.getManagerFeedback(managerAuth);

        assertThat(result).isEmpty();
        verify(feedbackRepository, never()).findAllByTravelIdInOrderByCreatedAtDesc(any());
    }

    @Test
    void getManagerFeedbackRejectsAdminAndTraveler() {
        assertForbidden(() -> service.getManagerFeedback(authFor("admin-1", "ROLE_ADMIN")));
        assertForbidden(() -> service.getManagerFeedback(authFor("traveler-1", "ROLE_TRAVELER")));
        verify(travelServiceClient, never()).getManagerTravelIds(any());
    }

    @Test
    void getManagerTravelerFeedbackIsRestrictedToOwnedTravelIdsAndTheSelectedTraveler() {
        var managerAuth = authFor("manager-1", "ROLE_TRAVEL_MANAGER");
        var selectedTravelerFeedback = feedback(TRAVEL_ID, "selected traveler");
        selectedTravelerFeedback.setTravelerId("traveler-9");
        when(travelServiceClient.getManagerTravelIds("manager-1")).thenReturn(List.of(TRAVEL_ID));
        when(feedbackRepository.findAllByTravelIdInAndTravelerIdOrderByCreatedAtDesc(List.of(TRAVEL_ID), "traveler-9"))
                .thenReturn(List.of(selectedTravelerFeedback));

        var result = service.getManagerTravelerFeedback("traveler-9", managerAuth);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).travelerId()).isEqualTo("traveler-9");
        verify(feedbackRepository).findAllByTravelIdInAndTravelerIdOrderByCreatedAtDesc(List.of(TRAVEL_ID), "traveler-9");
    }

    @Test
    void getManagerTravelerFeedbackRejectsNonManagers() {
        assertForbidden(() -> service.getManagerTravelerFeedback("traveler-9", authFor("traveler-9", "ROLE_TRAVELER")));
        verify(travelServiceClient, never()).getManagerTravelIds(any());
    }

    @Test
    void getAdminFeedbackReturnsAllFeedback() {
        var adminAuth = authFor("admin-1", "ROLE_ADMIN");
        var feedback = feedback(TRAVEL_ID, "admin-review");
        when(feedbackRepository.findAllByOrderByCreatedAtDesc()).thenReturn(List.of(feedback));

        var result = service.getAdminFeedback(adminAuth);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).comment()).isEqualTo("admin-review");
    }

    @Test
    void getAdminFeedbackRejectsManagerAndTraveler() {
        assertForbidden(() -> service.getAdminFeedback(authFor("manager-1", "ROLE_TRAVEL_MANAGER")));
        assertForbidden(() -> service.getAdminFeedback(authFor("traveler-1", "ROLE_TRAVELER")));
        verify(feedbackRepository, never()).findAllByOrderByCreatedAtDesc();
    }

    @Test
    void deleteFeedbackDelegatesAtomicPersistenceForAdmin() {
        var adminAuth = authFor("admin-1", "ROLE_ADMIN");
        UUID feedbackId = UUID.randomUUID();

        service.deleteFeedback(feedbackId, adminAuth);

        verify(feedbackPersistenceService).deleteWithEvent(feedbackId);
    }

    @Test
    void deleteFeedbackRejectsManagerAndTraveler() {
        UUID feedbackId = UUID.randomUUID();
        assertForbidden(() -> service.deleteFeedback(feedbackId, authFor("manager-1", "ROLE_TRAVEL_MANAGER")));
        assertForbidden(() -> service.deleteFeedback(feedbackId, authFor("traveler-1", "ROLE_TRAVELER")));
        verify(feedbackRepository, never()).findById(any());
    }

    @Test
    void deleteFeedbackReturnsNotFoundWhenMissing() {
        UUID feedbackId = UUID.randomUUID();
        doThrow(new ResponseStatusException(HttpStatus.NOT_FOUND, "Feedback not found"))
                .when(feedbackPersistenceService).deleteWithEvent(feedbackId);

        assertThatThrownBy(() -> service.deleteFeedback(feedbackId, authFor("admin-1", "ROLE_ADMIN")))
                .isInstanceOf(ResponseStatusException.class)
                .extracting("statusCode").isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void getTravelFeedbackAllowsManagerForOwnedTravelAndRejectsOtherManager() {
        var managerAuth = authFor("manager-1", "ROLE_TRAVEL_MANAGER");
        var feedback = feedback(TRAVEL_ID, "owned");
        when(travelServiceClient.getTravel(TRAVEL_ID, "manager-1", "TRAVEL_MANAGER"))
                .thenReturn(new TravelSnapshot(TRAVEL_ID, "Trip", null, null, "COMPLETED", "manager-1"));
        when(feedbackRepository.findAllByTravelIdOrderByCreatedAtDesc(TRAVEL_ID))
                .thenReturn(List.of(feedback));

        assertThat(service.getTravelFeedback(TRAVEL_ID, managerAuth)).hasSize(1);

        var otherManagerAuth = authFor("manager-2", "ROLE_TRAVEL_MANAGER");
        when(travelServiceClient.getTravel(TRAVEL_ID, "manager-2", "TRAVEL_MANAGER"))
                .thenReturn(new TravelSnapshot(TRAVEL_ID, "Trip", null, null, "COMPLETED", "manager-1"));
        assertForbidden(() -> service.getTravelFeedback(TRAVEL_ID, otherManagerAuth));
    }

    @Test
    void getTravelFeedbackAllowsAdminAndRejectsUnknownRole() {
        var adminAuth = authFor("admin-1", "ROLE_ADMIN");
        when(travelServiceClient.getTravel(TRAVEL_ID, "admin-1", "ADMIN"))
                .thenReturn(new TravelSnapshot(TRAVEL_ID, "Trip", null, null, "COMPLETED", "manager-1"));
        when(feedbackRepository.findAllByTravelIdOrderByCreatedAtDesc(TRAVEL_ID))
                .thenReturn(List.of(feedback(TRAVEL_ID, "all")));

        assertThat(service.getTravelFeedback(TRAVEL_ID, adminAuth)).hasSize(1);

        var supportAuth = authFor("support-1", "ROLE_SUPPORT");
        when(travelServiceClient.getTravel(TRAVEL_ID, "support-1", "SUPPORT"))
                .thenReturn(new TravelSnapshot(TRAVEL_ID, "Trip", null, null, "COMPLETED", "manager-1"));
        assertForbidden(() -> service.getTravelFeedback(TRAVEL_ID, supportAuth));
    }

    @Test
    void createRejectsOnDataIntegrityViolation() {
        stubEligibleSubscription("CONFIRMED", USER_ID, LocalDate.of(2025, 6, 14), "COMPLETED");
        when(feedbackRepository.existsBySubscriptionId(SUBSCRIPTION_ID)).thenReturn(false);
        when(feedbackPersistenceService.createWithEvent(any(Feedback.class)))
                .thenThrow(new DataIntegrityViolationException("duplicate"));

        assertThatThrownBy(() -> service.create(TRAVEL_ID,
                new CreateFeedbackRequest(SUBSCRIPTION_ID, 4, "Good trip"), authentication))
                .isInstanceOf(ResponseStatusException.class)
                .extracting("statusCode").isEqualTo(HttpStatus.CONFLICT);
    }

    private void assertForbidden(org.assertj.core.api.ThrowableAssert.ThrowingCallable callable) {
        assertThatThrownBy(callable)
                .isInstanceOf(ResponseStatusException.class)
                .extracting("statusCode").isEqualTo(HttpStatus.FORBIDDEN);
    }

    private UsernamePasswordAuthenticationToken authFor(String userId, String authority) {
        return new UsernamePasswordAuthenticationToken(userId, "",
                List.of(new SimpleGrantedAuthority(authority)));
    }

    private Feedback feedback(UUID travelId, String comment) {
        var feedback = new Feedback();
        feedback.setId(UUID.randomUUID());
        feedback.setTravelId(travelId);
        feedback.setSubscriptionId(SUBSCRIPTION_ID);
        feedback.setTravelerId(USER_ID);
        feedback.setRating(4);
        feedback.setComment(comment);
        return feedback;
    }

    private void stubEligibleSubscription(String status, String travelerId, LocalDate endDate, String travelStatus) {
        when(travelServiceClient.getSubscription(SUBSCRIPTION_ID, USER_ID, "TRAVELER"))
                .thenReturn(subscription(status, travelerId));
        when(travelServiceClient.getTravel(TRAVEL_ID, USER_ID, "TRAVELER"))
                .thenReturn(new TravelSnapshot(TRAVEL_ID, "Trip", endDate.minusDays(2), endDate,
                        travelStatus, "organizer"));
    }

    private SubscriptionSnapshot subscription(String status, String travelerId) {
        return new SubscriptionSnapshot(SUBSCRIPTION_ID, TRAVEL_ID, travelerId, status, Instant.now());
    }
}
