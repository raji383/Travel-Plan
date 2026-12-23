package travel_plan.feedback.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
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
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.web.server.ResponseStatusException;

import travel_plan.feedback.client.TravelServiceClient;
import travel_plan.feedback.client.dto.SubscriptionSnapshot;
import travel_plan.feedback.client.dto.TravelSnapshot;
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

    @Spy private Clock clock = Clock.fixed(Instant.parse("2025-06-15T12:00:00Z"), ZoneOffset.UTC);
    @InjectMocks private FeedbackService service;
    private UsernamePasswordAuthenticationToken authentication;

    @BeforeEach
    void setUp() {
        authentication = new UsernamePasswordAuthenticationToken(USER_ID, "",
                List.of(new SimpleGrantedAuthority("ROLE_TRAVELER")));
    }

    @Test
    void createSavesFeedbackForCompletedConfirmedSubscription() {
        stubEligibleSubscription("CONFIRMED", USER_ID, LocalDate.of(2025, 6, 14), "COMPLETED");
        when(feedbackRepository.existsBySubscriptionId(SUBSCRIPTION_ID)).thenReturn(false);
        when(feedbackRepository.save(any(Feedback.class))).thenAnswer(invocation -> invocation.getArgument(0));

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
                new CreateFeedbackRequest(SUBSCRIPTION_ID, 4, null), noRoleAuth))
                .isInstanceOf(ResponseStatusException.class)
                .extracting("statusCode").isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    void createRejectsOnDataIntegrityViolation() {
        stubEligibleSubscription("CONFIRMED", USER_ID, LocalDate.of(2025, 6, 14), "COMPLETED");
        when(feedbackRepository.existsBySubscriptionId(SUBSCRIPTION_ID)).thenReturn(false);
        when(feedbackRepository.save(any(Feedback.class)))
                .thenThrow(new DataIntegrityViolationException("duplicate"));

        assertThatThrownBy(() -> service.create(TRAVEL_ID,
                new CreateFeedbackRequest(SUBSCRIPTION_ID, 4, null), authentication))
                .isInstanceOf(ResponseStatusException.class)
                .extracting("statusCode").isEqualTo(HttpStatus.CONFLICT);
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
