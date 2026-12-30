package travel_plan.travel.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import travel_plan.travel.client.SearchIndexingClient;
import travel_plan.travel.client.SearchServiceClient;
import travel_plan.travel.exceptions.ApiException;
import travel_plan.travel.mapper.TravelMapper;
import travel_plan.travel.model.Travel;
import travel_plan.travel.model.enums.TravelStatus;
import travel_plan.travel.model.enums.SubscriptionStatus;
import travel_plan.travel.repository.DestinationRepository;
import travel_plan.travel.repository.MediaRepository;
import travel_plan.travel.repository.SubscriptionRepository;
import travel_plan.travel.repository.TravelRepository;
import travel_plan.travel.search.TravelIndexDocument;
import travel_plan.travel.search.TravelIndexDocumentMapper;

@ExtendWith(MockitoExtension.class)
class TravelServiceAuthAndStatusCoverageTest {

    @Mock private TravelRepository travelRepository;
    @Mock private TravelMapper travelMapper;
    @Mock private MediaRepository mediaRepository;
    @Mock private DestinationRepository destinationRepository;
    @Mock private SubscriptionRepository subscriptionRepository;
    @Mock private TravelEventOutboxService travelEventOutboxService;
    @Mock private TravelIndexDocumentMapper travelIndexDocumentMapper;
    @Mock private SearchServiceClient searchServiceClient;
    @Mock private SearchIndexingClient searchIndexingClient;
    @Mock private SubscriptionService subscriptionService;
    @InjectMocks private TravelService travelService;

    @BeforeEach
    void authenticateAsAdmin() {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                "admin-user", null, List.of(new SimpleGrantedAuthority("ROLE_ADMIN"))));
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void changeStatusToCancelledSkipsPublishValidation() {
        UUID travelId = UUID.randomUUID();
        Travel travel = travel(travelId, TravelStatus.DRAFT);
        when(travelRepository.findByIdForUpdate(travelId)).thenReturn(Optional.of(travel));
        when(travelIndexDocumentMapper.toDocument(travel)).thenReturn(new TravelIndexDocument());

        travelService.changeStatus(travelId, "admin-user", TravelStatus.CANCELLED);

        assertThat(travel.getStatus()).isEqualTo(TravelStatus.CANCELLED);
        assertThat(travel.getUpdatedBy()).isEqualTo("admin-user");
        verify(subscriptionService).cancelAllForTravel(travelId, "admin-user");
        verify(searchIndexingClient).indexTravel(eq(travelId), any(TravelIndexDocument.class));
    }

    @Test
    void unauthenticatedTokenAndMissingAuthenticationAreRejected() {
        UUID travelId = UUID.randomUUID();
        when(travelRepository.findDetailById(travelId))
                .thenReturn(Optional.of(travel(travelId, TravelStatus.PUBLISHED)));

        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("user", null));
        assertUnauthorized(() -> travelService.getTravels(null, null, null, null, null, 0, 10));
        assertUnauthorized(() -> travelService.getById(travelId));

        SecurityContextHolder.clearContext();
        assertUnauthorized(() -> travelService.getById(travelId));
    }

    @Test
    void confirmedParticipantCanOpenArchivedTravel() {
        UUID travelId = UUID.randomUUID();
        when(travelRepository.findDetailById(travelId))
                .thenReturn(Optional.of(travel(travelId, TravelStatus.ARCHIVED)));
        when(subscriptionRepository.findByTravel_IdAndTravelerIdAndStatus(
                travelId, "participant", SubscriptionStatus.CONFIRMED))
                .thenReturn(Optional.of(new travel_plan.travel.model.Subscription()));
        authenticateAs("participant");

        travelService.getById(travelId);

        verify(subscriptionRepository).findByTravel_IdAndTravelerIdAndStatus(
                travelId, "participant", SubscriptionStatus.CONFIRMED);
    }

    @Test
    void strangerCannotOpenArchivedTravel() {
        UUID travelId = UUID.randomUUID();
        when(travelRepository.findDetailById(travelId))
                .thenReturn(Optional.of(travel(travelId, TravelStatus.ARCHIVED)));
        authenticateAs("stranger");

        assertThatThrownBy(() -> travelService.getById(travelId))
                .isInstanceOf(ApiException.class)
                .extracting("status")
                .isEqualTo(HttpStatus.FORBIDDEN);
        verify(subscriptionRepository).findByTravel_IdAndTravelerIdAndStatus(
                travelId, "stranger", SubscriptionStatus.CONFIRMED);
    }

    private static void authenticateAs(String userId) {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                userId, null, List.of(new SimpleGrantedAuthority("ROLE_TRAVELER"))));
    }

    private static Travel travel(UUID id, TravelStatus status) {
        Travel travel = new Travel();
        travel.setId(id);
        travel.setTitle("Trip");
        travel.setStatus(status);
        travel.setStartDate(LocalDate.of(2026, 1, 1));
        travel.setEndDate(LocalDate.of(2026, 1, 10));
        travel.setBasePrice(BigDecimal.TEN);
        return travel;
    }

    private static void assertUnauthorized(Runnable action) {
        assertThatThrownBy(action::run)
                .isInstanceOf(ApiException.class)
                .extracting("status")
                .isEqualTo(HttpStatus.UNAUTHORIZED);
    }
}
