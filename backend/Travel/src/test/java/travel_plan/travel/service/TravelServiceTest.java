package travel_plan.travel.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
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
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import travel_plan.travel.client.SearchIndexingClient;
import travel_plan.travel.client.SearchServiceClient;
import travel_plan.travel.dto.request.CreateTravelRequest;
import travel_plan.travel.dto.request.UpdateDiscountRequest;
import travel_plan.travel.dto.request.UpdateTravelRequest;
import travel_plan.travel.dto.response.AvailabilityResponse;
import travel_plan.travel.dto.response.MediaResponse;
import travel_plan.travel.dto.response.PageResponse;
import travel_plan.travel.dto.response.TravelDetailResponse;
import travel_plan.travel.dto.response.TravelSummaryDto;
import travel_plan.travel.dto.response.ManagerStatsResponse;
import travel_plan.travel.dto.response.TravelSuggestionDto;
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
import travel_plan.travel.repository.DestinationRepository;
import travel_plan.travel.repository.MediaRepository;
import travel_plan.travel.repository.TravelRepository;
import travel_plan.travel.search.TravelIndexDocument;
import travel_plan.travel.search.TravelIndexDocumentMapper;
import travel_plan.travel.service.client.UserPaypalEmailResponse;
import travel_plan.travel.service.client.UserServiceFeignClient;

@ExtendWith(MockitoExtension.class)
class TravelServiceTest {

    @Mock
    private TravelRepository travelRepository;

    @Mock
    private MediaRepository mediaRepository;

    @Mock
    private DestinationRepository destinationRepository;

    @Mock
    private TravelEventOutboxService travelEventOutboxService;

    @Mock
    private SubscriptionService subscriptionService;

        @Mock
        private UserServiceFeignClient userServiceClient;

        @Mock
    private TravelIndexDocumentMapper travelIndexDocumentMapper;

    @Mock
    private SearchServiceClient searchServiceClient;

    @Mock
    private SearchIndexingClient searchIndexingClient;

    @Test
    void managerStatsUsePublishedAndCompletedAggregatesAndConfirmedTravelers() {
        when(travelRepository.countByCreatedByAndStatus("manager-1", TravelStatus.PUBLISHED)).thenReturn(3L);
        when(travelRepository.countCompletedByManager(eq("manager-1"), eq(TravelStatus.DRAFT),
                eq(TravelStatus.CANCELLED), any(LocalDate.class))).thenReturn(2L);
        when(travelRepository.countByCreatedBy("manager-1")).thenReturn(4L);
        when(travelRepository.countByCreatedByAndStatus("manager-1", TravelStatus.CANCELLED)).thenReturn(1L);
        when(subscriptionService.countDistinctTravelersServed(eq("manager-1"), any(LocalDate.class))).thenReturn(7L);

        ManagerStatsResponse result = new TravelService(
                travelRepository, mock(TravelMapper.class), mediaRepository, destinationRepository,
                mock(travel_plan.travel.repository.SubscriptionRepository.class),
                travelEventOutboxService, travelIndexDocumentMapper, searchServiceClient,
                searchIndexingClient, subscriptionService, userServiceClient).getManagerStats("manager-1");

        assertThat(result).isEqualTo(new ManagerStatsResponse(3, 2, 7, 4, 1));
        verify(travelRepository).countByCreatedByAndStatus("manager-1", TravelStatus.PUBLISHED);
        verify(travelRepository).countCompletedByManager(eq("manager-1"), eq(TravelStatus.DRAFT),
                eq(TravelStatus.CANCELLED), any(LocalDate.class));
    }

    @Spy
    private TravelMapper travelMapper = new TravelMapper();

    @InjectMocks
    private TravelService travelService;

    @BeforeEach
    void setUpSecurityContext() {
        UsernamePasswordAuthenticationToken auth = new UsernamePasswordAuthenticationToken(
                "admin-user", null,
                List.of(new SimpleGrantedAuthority("ROLE_ADMIN")));
        SecurityContextHolder.getContext().setAuthentication(auth);
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void internalManagerTravelIdsReturnsOwnedTravelIds() {
        UUID firstId = UUID.randomUUID();
        UUID secondId = UUID.randomUUID();
        Travel first = travel(firstId, "First");
        Travel second = travel(secondId, "Second");
        when(travelRepository.findByCreatedBy("manager-1")).thenReturn(List.of(first, second));

        List<UUID> result = travelService.getTravelIdsForInternal("manager-1");

        assertThat(result).containsExactly(firstId, secondId);
        verify(travelRepository).findByCreatedBy("manager-1");
    }

    @Test
    void getTravelsDelegatesSearchAndPaginationToSearchService() {
        var page = new PageResponse<TravelSummaryDto>(List.of(), 0, 10, 0, 0);
        when(searchServiceClient.searchTravels(
                eq(null), eq(null), eq(null), eq(null), eq(null),
                eq(null), eq(null), eq("date"), eq(0), eq(10)))
                .thenReturn(page);

        assertThat(travelService.getTravels(null, null, null, null, null, 0, 10)).isSameAs(page);
        verify(searchServiceClient).searchTravels(
                null, null, null, null, null, null, null, "date", 0, 10);
    }

    @Test
    void getTravelsPassesFiltersToSearchService() {
        when(searchServiceClient.searchTravels(
                eq("coast"), eq(TravelStatus.PUBLISHED),
                eq(LocalDate.of(2026, 1, 1)), eq(LocalDate.of(2026, 1, 10)),
                eq(TransportType.FLIGHT), eq(BigDecimal.valueOf(1)), eq(BigDecimal.valueOf(20)),
                eq("price-asc"), eq(1), eq(20)))
                .thenReturn(new PageResponse<>(List.of(), 1, 20, 0, 0));

        travelService.getTravels("coast", TravelStatus.PUBLISHED,
                LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 10),
                TransportType.FLIGHT, BigDecimal.valueOf(1), BigDecimal.valueOf(20),
                "price-asc", 1, 20);

        verify(searchServiceClient).searchTravels(
                "coast", TravelStatus.PUBLISHED,
                LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 10),
                TransportType.FLIGHT, BigDecimal.valueOf(1), BigDecimal.valueOf(20),
                "price-asc", 1, 20);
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
        void createSetsDraftAndCreatorAndIndexesTravel() {
                String creatorId = "1f4a8f69-8268-4f3e-9057-2862d76c18ac";
        CreateTravelRequest request = new CreateTravelRequest(
                "  New trip  ", "Description",
                LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 3),
                BigDecimal.valueOf(250), null);
        when(travelRepository.existsByCreatedBy(creatorId)).thenReturn(false);
        when(userServiceClient.getPaypalEmail(UUID.fromString(creatorId)))
                .thenReturn(new UserPaypalEmailResponse(UUID.fromString(creatorId), "manager@example.com"));
        UUID createdId = UUID.randomUUID();
        when(travelRepository.save(any(Travel.class)))
                .thenAnswer(invocation -> {
                    Travel t = invocation.getArgument(0);
                    t.setId(createdId);
                    return t;
                });
        when(travelIndexDocumentMapper.toDocument(any(Travel.class)))
                .thenReturn(new TravelIndexDocument());

        var response = travelService.create(request, creatorId);

        assertThat(response.title()).isEqualTo("New trip");
        assertThat(response.status()).isEqualTo(TravelStatus.DRAFT);
        verify(travelRepository)
                .save(org.mockito.ArgumentMatchers.argThat(saved -> saved.getCreatedBy().equals(creatorId)
                        && saved.getDiscountPercent().compareTo(BigDecimal.ZERO) == 0));
        verify(searchIndexingClient).indexTravel(eq(createdId), any(TravelIndexDocument.class));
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
        void updateAppliesRequestAndRecordsUpdaterAndIndexesTravel() {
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
        when(travelIndexDocumentMapper.toDocument(any(Travel.class)))
                .thenReturn(new TravelIndexDocument());

        var response = travelService.update(travelId.toString(), request, "admin-2");

        assertThat(response.title()).isEqualTo("Updated title");
        assertThat(existing.getDescription()).isEqualTo("Updated description");
        assertThat(existing.getUpdatedBy()).isEqualTo("admin-2");
        assertThat(response.basePrice()).isEqualByComparingTo("300");
        verify(searchIndexingClient).indexTravel(any(UUID.class), any(TravelIndexDocument.class));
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
    void cancelTravelUpdatesStatusAndIndexesTravel() {
        UUID travelId = UUID.randomUUID();
        Travel travel = travel(travelId, "Trip");
        travel.setStatus(TravelStatus.PUBLISHED);
        when(travelRepository.findById(travelId)).thenReturn(Optional.of(travel));
        when(travelIndexDocumentMapper.toDocument(any(Travel.class)))
                .thenReturn(new TravelIndexDocument());

        assertThat(travelService.cancelTravel(travelId.toString(), "admin"))
                .isEqualTo("Travel canceled successfully");
        assertThat(travel.getStatus()).isEqualTo(TravelStatus.CANCELLED);
        assertThat(travel.getUpdatedBy()).isEqualTo("admin");
        verify(travelRepository).save(travel);
        verify(subscriptionService).cancelAllForTravel(travelId, "admin");
        verify(searchIndexingClient).indexTravel(any(UUID.class), any(TravelIndexDocument.class));

        assertBadRequest(() -> travelService.cancelTravel(travelId.toString(), "admin"));
    }

    @Test
    void cancelTravelRejectsDraftAndArchivedTravels() {
        UUID travelId = UUID.randomUUID();
        Travel draft = travel(travelId, "Draft");
        Travel archived = travel(travelId, "Archived");
        archived.setStatus(TravelStatus.ARCHIVED);
        when(travelRepository.findById(travelId)).thenReturn(Optional.of(draft), Optional.of(archived));

        assertBadRequest(() -> travelService.cancelTravel(travelId.toString(), "admin"));
        assertBadRequest(() -> travelService.cancelTravel(travelId.toString(), "admin"));

        verify(travelRepository, never()).save(any(Travel.class));
        verifyNoInteractions(subscriptionService, searchIndexingClient);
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
    void discountTravelReturnsUpdatedPricesAndIndexesTravel() {
        UUID travelId = UUID.randomUUID();
        Travel travel = travel(travelId, "Trip");
        travel.setDiscountPercent(BigDecimal.ZERO);
        when(travelRepository.findById(travelId)).thenReturn(Optional.of(travel));
        when(travelRepository.save(travel)).thenReturn(travel);
        when(travelIndexDocumentMapper.toDocument(any(Travel.class)))
                .thenReturn(new TravelIndexDocument());

        var response = travelService.discountTravel(
                travelId.toString(), "admin", new UpdateDiscountRequest(BigDecimal.valueOf(20)));

        assertThat(response.basePrice()).isEqualByComparingTo("100");
        assertThat(response.discountPercent()).isEqualByComparingTo("20");
        assertThat(response.finalPrice()).isEqualByComparingTo("80.00");
        assertThat(travel.getUpdatedBy()).isEqualTo("admin");
        verify(searchIndexingClient).indexTravel(any(UUID.class), any(TravelIndexDocument.class));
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
        when(travelIndexDocumentMapper.toDocument(any(Travel.class)))
                .thenReturn(new TravelIndexDocument());

        travelService.changeStatus(travelId, "admin", TravelStatus.PUBLISHED);

        assertThat(travel.getStatus()).isEqualTo(TravelStatus.PUBLISHED);
        assertThat(travel.getUpdatedBy()).isEqualTo("admin");
        verify(searchIndexingClient).indexTravel(any(UUID.class), any(TravelIndexDocument.class));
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
    void deleteTravelDeletesDraftAndRemovesFromIndex() {
        UUID travelId = UUID.randomUUID();

        Travel draft = travel(travelId, "Draft");
        draft.setStatus(TravelStatus.DRAFT);

        when(travelRepository.findById(travelId))
                .thenReturn(Optional.of(draft));

        travelService.deleteTravel(travelId);

        verify(travelRepository).delete(draft);
        verify(searchIndexingClient).deleteTravelFromIndex(travelId);

        draft.setStatus(TravelStatus.PUBLISHED);

        assertThrows(ApiException.class,
                () -> travelService.deleteTravel(travelId));

        when(travelRepository.findById(travelId))
                .thenReturn(Optional.empty());

        assertNotFound(() -> travelService.deleteTravel(travelId));
    }

    @Test
    void archiveEndedTravelsArchivesPublishedTravelsAndIndexesThem() {
        LocalDate today = LocalDate.of(2026, 1, 10);
        UUID travelId = UUID.randomUUID();
        Travel travel = travel(travelId, "Ended");
        travel.setStatus(TravelStatus.PUBLISHED);
        TravelIndexDocument document = new TravelIndexDocument();
        when(travelRepository.findByStatusAndEndDateLessThanEqual(TravelStatus.PUBLISHED, today))
                .thenReturn(List.of(travel));
        when(travelRepository.save(travel)).thenReturn(travel);
        when(travelIndexDocumentMapper.toDocument(travel)).thenReturn(document);

        int archived = travelService.archiveEndedTravels(today);

        assertThat(archived).isEqualTo(1);
        assertThat(travel.getStatus()).isEqualTo(TravelStatus.ARCHIVED);
        assertThat(travel.getUpdatedBy()).isEqualTo("system");
        verify(travelRepository).save(travel);
        verify(searchIndexingClient).indexTravel(travelId, document);
    }

    @Test
    void archiveEndedTravelsReturnsZeroWhenNoneEnded() {
        LocalDate today = LocalDate.of(2026, 1, 10);
        when(travelRepository.findByStatusAndEndDateLessThanEqual(TravelStatus.PUBLISHED, today))
                .thenReturn(List.of());

        assertThat(travelService.archiveEndedTravels(today)).isZero();
        verify(travelRepository, never()).save(any(Travel.class));
        verifyNoInteractions(travelIndexDocumentMapper, searchIndexingClient);
    }

    @Test
    void getTravelsForManagerCanBrowsePublishedTravels() {
        authenticate("manager-1", "TRAVEL_MANAGER");
        var page = new PageResponse<TravelSummaryDto>(List.of(), 0, 10, 0, 2);
        when(searchServiceClient.searchTravels(
                eq("q"), eq(TravelStatus.PUBLISHED),
                eq(null), eq(null), eq(null), eq(null), eq(null), eq("date"), eq(0), eq(10)))
                .thenReturn(page);

        assertThat(travelService.getTravels("q", TravelStatus.PUBLISHED, null, null, null, 0, 10))
                .isSameAs(page);
        verify(searchServiceClient).searchTravels(
                "q", TravelStatus.PUBLISHED, null, null, null, null, null, "date", 0, 10);
        verifyNoInteractions(travelRepository);
    }

    @Test
    void getTravelsForManagerWithNoStatusShowsAllOwnedTravels() {
        authenticate("manager-1", "TRAVEL_MANAGER");
        UUID ownedId = UUID.randomUUID();
        Travel owned = travel(ownedId, "Own draft");
        when(travelRepository.findByCreatedBy("manager-1")).thenReturn(List.of(owned));
        var page = new PageResponse<TravelSummaryDto>(List.of(), 0, 10, 0, 0);
        when(searchServiceClient.searchTravelsByIds(
                eq(List.of(ownedId)), eq(null), eq((TravelStatus) null),
                eq(null), eq(null), eq(null), eq(null), eq(null), eq("date"), eq(0), eq(10)))
                .thenReturn(page);

        var result = travelService.getTravels(null, null, null, null, null, 0, 10);

        assertThat(result).isSameAs(page);
        verify(searchServiceClient).searchTravelsByIds(List.of(ownedId), null, null,
                null, null, null, null, null, "date", 0, 10);
    }

    @Test
    void getTravelsForManagerCanFilterOnlyTheirOwnPrivateTravels() {
        authenticate("manager-1", "TRAVEL_MANAGER");
        UUID ownedId = UUID.randomUUID();
        Travel owned = travel(ownedId, "Own draft");
        when(travelRepository.findByCreatedBy("manager-1")).thenReturn(List.of(owned));
        var page = new PageResponse<TravelSummaryDto>(List.of(), 0, 10, 0, 0);
        when(searchServiceClient.searchTravelsByIds(
                eq(List.of(ownedId)), eq(null), eq(TravelStatus.DRAFT),
                eq(null), eq(null), eq(null), eq(null), eq(null), eq("date"), eq(0), eq(10)))
                .thenReturn(page);

        var result = travelService.getTravels(null, TravelStatus.DRAFT, null, null, null, 0, 10);

        assertThat(result.content()).isEmpty();
        assertThat(result.page()).isZero();
        assertThat(result.size()).isEqualTo(10);
        assertThat(result.totalElements()).isZero();
        assertThat(result.totalPages()).isZero();
        verify(searchServiceClient).searchTravelsByIds(List.of(ownedId), null, TravelStatus.DRAFT,
                null, null, null, null, null, "date", 0, 10);
    }

    @Test
    void getTravelsForTravelerDefaultsToPublishedStatus() {
        authenticate("traveler-1", "TRAVELER");
        var publishedPage = new PageResponse<TravelSummaryDto>(List.of(), 0, 10, 0, 0);
        when(searchServiceClient.searchTravels(
                eq(null), eq(TravelStatus.PUBLISHED),
                eq(null), eq(null), eq(null), eq(null), eq(null), eq("date"), eq(0), eq(10)))
                .thenReturn(publishedPage);

        assertThat(travelService.getTravels(null, null, null, null, null, 0, 10))
                .isSameAs(publishedPage);
        assertThat(travelService.getTravels(null, TravelStatus.DRAFT, null, null, null, 0, 10))
                .isSameAs(publishedPage);
        verify(searchServiceClient, org.mockito.Mockito.times(2)).searchTravels(
                null, TravelStatus.PUBLISHED, null, null, null, null, null, "date", 0, 10);
    }

    @Test
    void getSuggestionsDelegatesToSearchService() {
        var suggestions = List.of(new TravelSuggestionDto(
                UUID.randomUUID(), "Rabat", TravelSuggestionDto.Type.DESTINATION));
        when(searchServiceClient.getSuggestions("rab")).thenReturn(suggestions);

        assertThat(travelService.getSuggestions("rab")).isEqualTo(suggestions);
        verify(searchServiceClient).getSuggestions("rab");
    }

    @Test
    void getTravelSummariesByIdsReturnsEmptyForNullOrEmptyIds() {
        assertThat(travelService.getTravelSummariesByIds(null)).isEmpty();
        assertThat(travelService.getTravelSummariesByIds(List.of())).isEmpty();
        verifyNoInteractions(travelRepository, destinationRepository, mediaRepository);
    }

    @Test
    void getTravelSummariesByIdsMapsDestinationCountsAndFirstMediaUrl() {
        UUID firstId = UUID.randomUUID();
        UUID secondId = UUID.randomUUID();
        Travel first = travel(firstId, "First");
        first.setStatus(TravelStatus.PUBLISHED);
        first.setDiscountPercent(BigDecimal.TEN);
        Travel second = travel(secondId, "Second");
        List<UUID> ids = List.of(firstId, secondId);

        DestinationRepository.TravelCount count = mock(DestinationRepository.TravelCount.class);
        when(count.getTravelId()).thenReturn(firstId);
        when(count.getTotal()).thenReturn(3L);
        MediaRepository.TravelMedia firstMedia = mock(MediaRepository.TravelMedia.class);
        when(firstMedia.getTravelId()).thenReturn(firstId);
        when(firstMedia.getMediaUrl()).thenReturn("first-url");
        MediaRepository.TravelMedia duplicateMedia = mock(MediaRepository.TravelMedia.class);
        when(duplicateMedia.getTravelId()).thenReturn(firstId);
        when(duplicateMedia.getMediaUrl()).thenReturn("second-url");

        when(travelRepository.findAllById(ids)).thenReturn(List.of(second, first));
        when(destinationRepository.countByTravelIds(ids)).thenReturn(List.of(count));
        when(mediaRepository.findTravelMediaByTravelIds(ids))
                .thenReturn(List.of(firstMedia, duplicateMedia));

        List<TravelSummaryDto> summaries = travelService.getTravelSummariesByIds(ids);

        assertThat(summaries).hasSize(2);
        TravelSummaryDto firstSummary = summaries.get(0);
        assertThat(firstSummary.id()).isEqualTo(firstId);
        assertThat(firstSummary.title()).isEqualTo("First");
        assertThat(firstSummary.startDate()).isEqualTo(LocalDate.of(2026, 1, 1));
        assertThat(firstSummary.endDate()).isEqualTo(LocalDate.of(2026, 1, 2));
        assertThat(firstSummary.basePrice()).isEqualByComparingTo("100");
        assertThat(firstSummary.discountPercent()).isEqualByComparingTo("10");
        assertThat(firstSummary.status()).isEqualTo(TravelStatus.PUBLISHED);
        assertThat(firstSummary.destinationCount()).isEqualTo(3L);
        assertThat(firstSummary.mediaUrl()).isEqualTo("first-url");

        TravelSummaryDto secondSummary = summaries.get(1);
        assertThat(secondSummary.id()).isEqualTo(secondId);
        assertThat(secondSummary.destinationCount()).isZero();
        assertThat(secondSummary.mediaUrl()).isNull();
    }

    @Test
    void cleanupManagerTravelsBlocksBeforeChangingAnythingWhenTravelIsInProgress() {
        UUID managerId = UUID.randomUUID();
        Travel current = travel(UUID.randomUUID(), "Current");
        current.setStatus(TravelStatus.PUBLISHED);
        current.setStartDate(LocalDate.of(2026, 6, 1));
        current.setEndDate(LocalDate.of(2026, 6, 10));
        when(travelRepository.findByCreatedBy(managerId.toString())).thenReturn(List.of(current));

        assertThatThrownBy(() -> travelService.cleanupManagerTravels(
                managerId, LocalDate.of(2026, 6, 5)))
                .isInstanceOf(ApiException.class)
                .extracting("status")
                .isEqualTo(HttpStatus.CONFLICT);

        verify(travelRepository, never()).save(any(Travel.class));
        verify(travelRepository, never()).delete(any(Travel.class));
    }

    @Test
    void cleanupManagerTravelsCancelsUpcomingAndDeletesDrafts() {
        UUID managerId = UUID.randomUUID();
        LocalDate today = LocalDate.of(2026, 6, 5);
        Travel upcoming = travel(UUID.randomUUID(), "Upcoming");
        upcoming.setStatus(TravelStatus.PUBLISHED);
        upcoming.setStartDate(today.plusDays(10));
        upcoming.setEndDate(today.plusDays(12));
        Travel draft = travel(UUID.randomUUID(), "Draft");
        draft.setStatus(TravelStatus.DRAFT);
        when(travelRepository.findByCreatedBy(managerId.toString())).thenReturn(List.of(upcoming, draft));
        when(travelIndexDocumentMapper.toDocument(upcoming)).thenReturn(new TravelIndexDocument());

        travelService.cleanupManagerTravels(managerId, today);

        assertThat(upcoming.getStatus()).isEqualTo(TravelStatus.CANCELLED);
        verify(subscriptionService).cancelAllForTravel(upcoming.getId(), "account-deletion");
        verify(travelRepository).delete(draft);
        verify(travelEventOutboxService).enqueueDelete(draft.getId());
        verify(searchIndexingClient).deleteTravelFromIndex(draft.getId());
    }

    @Test
    void getByIdAllowsManagersToActAsTravelersButKeepsPrivateTravelsOwned() {
        UUID travelId = UUID.randomUUID();
        Travel travel = travel(travelId, "Travel");
        travel.setCreatedBy("manager-1");
        travel.setStatus(TravelStatus.PUBLISHED);
        when(travelRepository.findDetailById(travelId)).thenReturn(Optional.of(travel));
        when(mediaRepository.findByTravelIdOrderByIdAsc(travelId)).thenReturn(List.of());

        authenticate("manager-1", "TRAVEL_MANAGER");
        assertThat(travelService.getById(travelId)).isNotNull();

        authenticate("manager-2", "TRAVEL_MANAGER");
        assertThat(travelService.getById(travelId)).isNotNull();

        authenticate("traveler-1", "TRAVELER");
        assertThat(travelService.getById(travelId)).isNotNull();

        travel.setStatus(TravelStatus.DRAFT);
        authenticate("manager-1", "TRAVEL_MANAGER");
        assertThat(travelService.getById(travelId)).isNotNull();
        authenticate("manager-2", "TRAVEL_MANAGER");
        assertForbidden(() -> travelService.getById(travelId));
        authenticate("traveler-1", "TRAVELER");
        assertForbidden(() -> travelService.getById(travelId));
    }

    @Test
    void managerCanOnlyModifyOwnTravelsAndTravelerCannotModify() {
        UUID travelId = UUID.randomUUID();
        Travel own = travel(travelId, "Own");
        own.setCreatedBy("manager-1");
        own.setStatus(TravelStatus.PUBLISHED);
        when(travelRepository.findById(travelId)).thenReturn(Optional.of(own));
        when(travelIndexDocumentMapper.toDocument(own)).thenReturn(new TravelIndexDocument());

        authenticate("manager-1", "TRAVEL_MANAGER");
        assertThat(travelService.cancelTravel(travelId.toString(), "manager-1"))
                .isEqualTo("Travel canceled successfully");

        Travel other = travel(travelId, "Other");
        other.setCreatedBy("manager-2");
        when(travelRepository.findById(travelId)).thenReturn(Optional.of(other));
        assertForbidden(() -> travelService.cancelTravel(travelId.toString(), "manager-1"));
        assertForbidden(() -> travelService.update(travelId.toString(),
                new UpdateTravelRequest("Changed title", null, null, null, null), "manager-1"));

        authenticate("traveler-1", "TRAVELER");
        assertForbidden(() -> travelService.cancelTravel(travelId.toString(), "traveler-1"));
    }

    @Test
    void cancelAndDiscountThrowNotFoundWhenTravelDoesNotExist() {
        UUID travelId = UUID.randomUUID();
        when(travelRepository.findById(travelId)).thenReturn(Optional.empty());

        assertNotFound(() -> travelService.cancelTravel(travelId.toString(), "admin"));
        assertNotFound(() -> travelService.discountTravel(
                travelId.toString(), "admin", new UpdateDiscountRequest(BigDecimal.TEN)));
    }

    @Test
    void requestsRequireAuthenticationAndARoleAuthority() {
        SecurityContextHolder.clearContext();
        assertUnauthorized(() -> travelService.getTravels(null, null, null, null, null, 0, 10));

        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                "user-1", null, List.of(new SimpleGrantedAuthority("SCOPE_read"))));
        assertForbidden(() -> travelService.getTravels(null, null, null, null, null, 0, 10));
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

    private static void assertForbidden(Runnable action) {
        assertThatThrownBy(action::run)
                .isInstanceOf(ApiException.class)
                .extracting("status")
                .isEqualTo(HttpStatus.FORBIDDEN);
    }

    private static void assertUnauthorized(Runnable action) {
        assertThatThrownBy(action::run)
                .isInstanceOf(ApiException.class)
                .extracting("status")
                .isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    private static void authenticate(String userId, String role) {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                userId, null, List.of(new SimpleGrantedAuthority("ROLE_" + role))));
    }

    private static Media media(String url, String publicId) {
        Media media = new Media();
        media.setId(UUID.randomUUID());
        media.setImageUrl(url);
        media.setPublicId(publicId);
        return media;
    }

}
