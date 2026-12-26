package travel_plan.travel.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.context.ApplicationEventPublisher;

import travel_plan.travel.dto.request.CreateTravelRequest;
import travel_plan.travel.dto.request.UpdateDiscountRequest;
import travel_plan.travel.dto.request.UpdateTravelRequest;
import travel_plan.travel.dto.response.AvailabilityResponse;
import travel_plan.travel.dto.response.MediaResponse;
import travel_plan.travel.dto.response.PopularDestinationResponse;
import travel_plan.travel.dto.response.TravelDetailResponse;
import travel_plan.travel.dto.response.TravelSummaryDto;
import travel_plan.travel.exceptions.ApiException;
import travel_plan.travel.mapper.TravelMapper;
import travel_plan.travel.model.Accommodation;
import travel_plan.travel.model.Activity;
import travel_plan.travel.model.Destination;
import travel_plan.travel.model.Media;
import travel_plan.travel.model.Transportation;
import travel_plan.travel.model.Travel;
import travel_plan.travel.model.enums.TransportType;
import travel_plan.travel.model.enums.TravelStatus;
import travel_plan.travel.repository.MediaRepository;
import travel_plan.travel.repository.TravelRepository;
import travel_plan.travel.search.service.TravelSearchService;
import travel_plan.travel.service.client.UserPaypalEmailResponse;
import travel_plan.travel.service.client.UserServiceFeignClient;

@ExtendWith(MockitoExtension.class)
class TravelServiceTest {

    @Mock
    private TravelRepository travelRepository;

    @Mock
    private MediaRepository mediaRepository;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    @Mock
    private TravelSearchService travelSearchService;

    @Mock
    private TravelGraphService travelGraphService;

    @Mock
    private SubscriptionService subscriptionService;

        @Mock
        private UserServiceFeignClient userServiceClient;

    @Spy
    private TravelMapper travelMapper = new TravelMapper();

    @InjectMocks
    private TravelService travelService;

    @Test
    void getTravelsDelegatesSearchAndPaginationToElasticsearchSearchService() {
        var page = new travel_plan.travel.dto.response.PageResponse<TravelSummaryDto>(List.of(), 0, 10, 0, 0);
        when(travelSearchService.search(null, null, null, null, null, 0, 10)).thenReturn(page);

        assertThat(travelService.getTravels(null, null, null, null, null, 0, 10)).isSameAs(page);
        verify(travelSearchService).search(null, null, null, null, null, 0, 10);
    }

    @Test
    void getTravelsPassesFiltersToSearchService() {
        when(travelSearchService.search(
                "coast", TravelStatus.PUBLISHED,
                LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 10),
                TransportType.FLIGHT, 1, 20))
                .thenReturn(new travel_plan.travel.dto.response.PageResponse<>(List.of(), 1, 20, 0, 0));

        travelService.getTravels("coast", TravelStatus.PUBLISHED,
                LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 10),
                TransportType.FLIGHT, 1, 20);

        verify(travelSearchService).search("coast", TravelStatus.PUBLISHED,
                LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 10),
                TransportType.FLIGHT, 1, 20);
    }

        @Test
        void managerTravelSearchIsScopedToManagerId() {
                when(travelSearchService.search(null, null, null, null, null, 0, 10, "manager-1"))
                                .thenReturn(new travel_plan.travel.dto.response.PageResponse<>(List.of(), 0, 10, 0, 0));

                travelService.getTravels(null, null, null, null, null, 0, 10, "manager-1");

                verify(travelSearchService).search(null, null, null, null, null, 0, 10, "manager-1");
        }

    @Test
    void getByIdReturnsAllTravelMedia() {
        UUID travelId = UUID.randomUUID();
        Travel travel = travel(travelId, "Travel");
        Media firstMedia = media("first-image", "first-public-id");
        Media secondMedia = media("second-image", "second-public-id");
        when(travelRepository.findDetailById(travelId)).thenReturn(Optional.of(travel));
        when(mediaRepository.findByTravelIdOrderByIdAsc(travelId))
                .thenReturn(List.of(firstMedia, secondMedia));

        TravelDetailResponse response = travelService.getById(travelId);

        assertThat(response.images()).containsExactly(
                new MediaResponse(firstMedia.getId(), "first-image", "first-public-id"),
                new MediaResponse(secondMedia.getId(), "second-image", "second-public-id"));
        verify(mediaRepository).findByTravelIdOrderByIdAsc(travelId);
    }

    @Test
    void getByIdThrowsWhenTravelDoesNotExist() {
        UUID travelId = UUID.randomUUID();
        when(travelRepository.findDetailById(travelId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> travelService.getById(travelId))
                .isInstanceOf(ApiException.class)
                .extracting("status")
                .isEqualTo(HttpStatus.NOT_FOUND);
        verifyNoInteractions(mediaRepository);
    }

    @Test
    void getPopularDestinationsDelegatesToGraphService() {
        List<PopularDestinationResponse> popularDestinations = List.of(
                new PopularDestinationResponse("Rabat", 4));
        when(travelGraphService.getPopularDestinations()).thenReturn(popularDestinations);

        assertThat(travelService.getPopularDestinations()).isEqualTo(popularDestinations);
    }

    @Test
    void createSetsDraftAndCreatorBeforeSaving() {
        String creatorId = "1f4a8f69-8268-4f3e-9057-2862d76c18ac";
        CreateTravelRequest request = new CreateTravelRequest(
                "  New trip  ", "Description",
                LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 3),
                BigDecimal.valueOf(250), null);
        when(travelRepository.existsByCreatedBy(creatorId)).thenReturn(false);
        when(userServiceClient.getPaypalEmail(UUID.fromString(creatorId)))
                .thenReturn(new UserPaypalEmailResponse(UUID.fromString(creatorId), "manager@example.com"));
        when(travelRepository.save(any(Travel.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        var response = travelService.create(request, creatorId);

        assertThat(response.title()).isEqualTo("New trip");
        assertThat(response.status()).isEqualTo(TravelStatus.DRAFT);
        verify(travelRepository)
                .save(org.mockito.ArgumentMatchers.argThat(saved -> saved.getCreatedBy().equals(creatorId)
                        && saved.getDiscountPercent().compareTo(BigDecimal.ZERO) == 0));
        verify(travelGraphService).syncTravel(org.mockito.ArgumentMatchers.argThat(saved ->
                saved.getTitle().equals("New trip")));
    }

    @Test
    void firstTravelRequiresPayoutEmail() {
        String creatorId = "1f4a8f69-8268-4f3e-9057-2862d76c18ac";
        CreateTravelRequest request = new CreateTravelRequest(
                "First trip", "Description",
                LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 3),
                BigDecimal.valueOf(250), null);
        when(travelRepository.existsByCreatedBy(creatorId)).thenReturn(false);
        when(userServiceClient.getPaypalEmail(UUID.fromString(creatorId)))
                .thenReturn(new UserPaypalEmailResponse(UUID.fromString(creatorId), null));

        assertThatThrownBy(() -> travelService.create(request, creatorId))
                .isInstanceOfSatisfying(ApiException.class, exception -> {
                    assertThat(exception.getStatus().value()).isEqualTo(428);
                    assertThat(exception).hasMessage(
                            "Add a PayPal payout email before creating your first travel.");
                });
        verify(travelRepository, org.mockito.Mockito.never()).save(any(Travel.class));
    }

    @Test
    void updateAppliesRequestAndRecordsUpdater() {
        UUID travelId = UUID.randomUUID();
        Travel existing = travel(travelId, "Old title");
        UpdateTravelRequest request = new UpdateTravelRequest(
                "  Updated title  ", "Updated description",
                LocalDate.of(2026, 2, 1), LocalDate.of(2026, 2, 4),
                BigDecimal.valueOf(300));
        when(travelRepository.findById(travelId)).thenReturn(Optional.of(existing));
        when(subscriptionService.availability(travelId))
                .thenReturn(new AvailabilityResponse(travelId, 10, 0, 10));
        when(travelRepository.save(existing)).thenReturn(existing);

        var response = travelService.update(travelId.toString(), request, "admin-2");

        assertThat(response.title()).isEqualTo("Updated title");
        assertThat(existing.getDescription()).isEqualTo("Updated description");
        assertThat(existing.getUpdatedBy()).isEqualTo("admin-2");
        assertThat(response.basePrice()).isEqualByComparingTo("300");
        verify(travelGraphService).syncTravel(existing);
    }

    @Test
    void updateRejectsDateChangesWhileSubscriptionsAreActive() {
        UUID travelId = UUID.randomUUID();
        Travel existing = travel(travelId, "Trip");
        UpdateTravelRequest request = new UpdateTravelRequest(
                "Trip", null, LocalDate.of(2026, 3, 1), null, null);
        when(travelRepository.findById(travelId)).thenReturn(Optional.of(existing));
        when(subscriptionService.availability(travelId))
                .thenReturn(new AvailabilityResponse(travelId, 10, 1, 9));

        assertThatThrownBy(() -> travelService.update(travelId.toString(), request, "admin-1"))
                .isInstanceOf(ApiException.class)
                .hasMessage("Dates cannot change while there are active subscriptions");
        verify(travelRepository, org.mockito.Mockito.never()).save(any(Travel.class));
    }

    @Test
    void updateThrowsWhenTravelDoesNotExist() {
        UUID travelId = UUID.randomUUID();
        when(travelRepository.findById(travelId)).thenReturn(Optional.empty());

        assertNotFound(() -> travelService.update(
                travelId.toString(),
                new UpdateTravelRequest("Title", null, null, null, null),
                "admin"));
    }

        @Test
        void managerCanUpdateOwnedTravelButNotAnotherManagersTravel() {
                UUID travelId = UUID.randomUUID();
                Travel owned = travel(travelId, "Owned trip");
                owned.setCreatedBy("manager-1");
                when(travelRepository.findById(travelId)).thenReturn(Optional.of(owned));
                when(travelRepository.save(owned)).thenReturn(owned);
                UpdateTravelRequest request = new UpdateTravelRequest("Updated", null, null, null, null);

                travelService.update(travelId.toString(), request, "manager-1", false);

                assertThatThrownBy(() -> travelService.update(travelId.toString(), request, "manager-2", false))
                                .isInstanceOf(ApiException.class)
                                .extracting("status")
                                .isEqualTo(HttpStatus.FORBIDDEN);
        }

    @Test
    void cancelTravelUpdatesStatusAndRejectsAlreadyCancelledTravel() {
        UUID travelId = UUID.randomUUID();
        Travel travel = travel(travelId, "Trip");
        when(travelRepository.findById(travelId)).thenReturn(Optional.of(travel));

        assertThat(travelService.cancelTravel(travelId.toString(), "admin"))
                .isEqualTo("Travel canceled successfully");
        assertThat(travel.getStatus()).isEqualTo(TravelStatus.CANCELLED);
        assertThat(travel.getUpdatedBy()).isEqualTo("admin");
        verify(travelRepository).save(travel);
        verify(subscriptionService).cancelAllForTravel(travelId, "admin");

        assertBadRequest(() -> travelService.cancelTravel(travelId.toString(), "admin"));
    }

    @Test
    void changingStatusToCancelledAlsoCancelsSubscriptions() {
        UUID travelId = UUID.randomUUID();
        Travel travel = travel(travelId, "Trip");
        travel.setStatus(TravelStatus.PUBLISHED);
        when(travelRepository.findByIdForUpdate(travelId)).thenReturn(Optional.of(travel));

        travelService.changeStatus(travelId, "admin", TravelStatus.CANCELLED);

        assertThat(travel.getStatus()).isEqualTo(TravelStatus.CANCELLED);
        verify(subscriptionService).cancelAllForTravel(travelId, "admin");
    }

    @Test
    void discountTravelReturnsUpdatedPrices() {
        UUID travelId = UUID.randomUUID();
        Travel travel = travel(travelId, "Trip");
        travel.setDiscountPercent(BigDecimal.ZERO);
        when(travelRepository.findById(travelId)).thenReturn(Optional.of(travel));
        when(travelRepository.save(travel)).thenReturn(travel);

        var response = travelService.discountTravel(
                travelId.toString(), "admin", new UpdateDiscountRequest(BigDecimal.valueOf(20)));

        assertThat(response.basePrice()).isEqualByComparingTo("100");
        assertThat(response.discountPercent()).isEqualByComparingTo("20");
        assertThat(response.finalPrice()).isEqualByComparingTo("80.00");
        assertThat(travel.getUpdatedBy()).isEqualTo("admin");
    }

    @Test
    void changeStatusRejectsMissingTravelInvalidTransitionAndEmptyPublishedTravel() {
        UUID travelId = UUID.randomUUID();
        when(travelRepository.findByIdForUpdate(travelId)).thenReturn(Optional.empty());
        assertNotFound(() -> travelService.changeStatus(travelId, "admin", TravelStatus.PUBLISHED));

        Travel cancelled = travel(travelId, "Cancelled");
        cancelled.setStatus(TravelStatus.CANCELLED);
        when(travelRepository.findByIdForUpdate(travelId)).thenReturn(Optional.of(cancelled));
        assertBadRequest(() -> travelService.changeStatus(travelId, "admin", TravelStatus.PUBLISHED));

        Travel draft = travel(travelId, "Draft");
        when(travelRepository.findByIdForUpdate(travelId)).thenReturn(Optional.of(draft));
        assertBadRequest(() -> travelService.changeStatus(travelId, "admin", TravelStatus.PUBLISHED));
    }

    @Test
    void changeStatusPublishesWhenIncludedCostsFitAndIgnoresOptionalActivities() {
        UUID travelId = UUID.randomUUID();
        Travel travel = travel(travelId, "Ready trip");
        travel.setBasePrice(BigDecimal.valueOf(220));
        travel.setDiscountPercent(BigDecimal.valueOf(10));
        Transportation transportation = new Transportation();
        transportation.setPrice(BigDecimal.valueOf(30));
        travel.getTransportations().add(transportation);

        Destination destination = new Destination();
        Accommodation accommodation = new Accommodation();
        accommodation.setPrice(BigDecimal.valueOf(50));
        destination.getAccommodations().add(accommodation);
        Activity included = new Activity();
        included.setPrice(BigDecimal.valueOf(100));
        destination.getActivities().add(included);
        Activity optional = new Activity();
        optional.setOptional(true);
        optional.setPrice(BigDecimal.valueOf(500));
        destination.getActivities().add(optional);
        travel.getDestinations().add(destination);
        when(travelRepository.findByIdForUpdate(travelId)).thenReturn(Optional.of(travel));

        travelService.changeStatus(travelId, "admin", TravelStatus.PUBLISHED);

        assertThat(travel.getStatus()).isEqualTo(TravelStatus.PUBLISHED);
        assertThat(travel.getUpdatedBy()).isEqualTo("admin");
    }

    @Test
    void changeStatusRejectsIncludedCostsAboveSellingPrice() {
        UUID travelId = UUID.randomUUID();
        Travel travel = travel(travelId, "Too expensive");
        Transportation transportation = new Transportation();
        transportation.setPrice(BigDecimal.valueOf(101));
        travel.getTransportations().add(transportation);
        travel.addDestination(new Destination());
        when(travelRepository.findByIdForUpdate(travelId)).thenReturn(Optional.of(travel));

        assertThatThrownBy(() -> travelService.changeStatus(
                travelId, "admin", TravelStatus.PUBLISHED))
                .isInstanceOf(ApiException.class)
                .extracting("status")
                .isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    void deleteTravelDeletesDraftAndRejectsNonDraftOrMissingTravel() {
        UUID travelId = UUID.randomUUID();

        Travel draft = travel(travelId, "Draft");
        draft.setStatus(TravelStatus.DRAFT);

        when(travelRepository.findById(travelId))
                .thenReturn(Optional.of(draft));

        travelService.deleteTravel(travelId);

        verify(travelRepository).delete(draft);
        verify(travelGraphService).deleteTravel(travelId);

        draft.setStatus(TravelStatus.PUBLISHED);

        assertThrows(ApiException.class,
                () -> travelService.deleteTravel(travelId));

        when(travelRepository.findById(travelId))
                .thenReturn(Optional.empty());

        assertNotFound(() -> travelService.deleteTravel(travelId));
    }

    private static Travel travel(UUID id, String title) {
        Travel travel = new Travel();
        travel.setId(id);
        travel.setTitle(title);
        travel.setStartDate(LocalDate.of(2026, 1, 1));
        travel.setEndDate(LocalDate.of(2026, 1, 2));
        travel.setBasePrice(BigDecimal.valueOf(100));
        return travel;
    }

    private static void assertBadRequest(Runnable action) {
        assertThatThrownBy(action::run)
                .isInstanceOf(ApiException.class)
                .extracting("status")
                .isEqualTo(HttpStatus.BAD_REQUEST);
    }

    private static void assertNotFound(Runnable action) {
        assertThatThrownBy(action::run)
                .isInstanceOf(ApiException.class)
                .extracting("status")
                .isEqualTo(HttpStatus.NOT_FOUND);
    }

    private static Media media(String url, String publicId) {
        Media media = new Media();
        media.setId(UUID.randomUUID());
        media.setImageUrl(url);
        media.setPublicId(publicId);
        return media;
    }

}
