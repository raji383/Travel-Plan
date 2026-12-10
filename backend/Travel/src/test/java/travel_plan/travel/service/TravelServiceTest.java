package travel_plan.travel.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.nio.file.AccessDeniedException;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentMatchers;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;

import travel_plan.travel.dto.request.CreateTravelRequest;
import travel_plan.travel.dto.request.UpdateDiscountRequest;
import travel_plan.travel.dto.request.UpdateTravelRequest;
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
import travel_plan.travel.repository.DestinationRepository;
import travel_plan.travel.repository.MediaRepository;
import travel_plan.travel.repository.TravelRepository;

@ExtendWith(MockitoExtension.class)
class TravelServiceTest {

    @Mock
    private TravelRepository travelRepository;

    @Mock
    private DestinationRepository destinationRepository;

    @Mock
    private MediaRepository mediaRepository;

    @Mock
    private TravelGraphService travelGraphService;

    @Spy
    private TravelMapper travelMapper = new TravelMapper();

    @InjectMocks
    private TravelService travelService;

    @Test
    void getTravelsReturnsFirstMediaUsingOneBatchedLookup() {
        Travel firstTravel = travel(UUID.randomUUID(), "First");
        Travel secondTravel = travel(UUID.randomUUID(), "Second");
        List<UUID> travelIds = List.of(firstTravel.getId(), secondTravel.getId());
        when(travelRepository.findAll(
                ArgumentMatchers.<Specification<Travel>>any(),
                any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(firstTravel, secondTravel)));
        when(destinationRepository.countByTravelIds(travelIds)).thenReturn(List.of());
        when(mediaRepository.findTravelMediaByTravelIds(travelIds)).thenReturn(List.of(
                mediaProjection(firstTravel.getId(), "first-image"),
                mediaProjection(firstTravel.getId(), "second-image"),
                mediaProjection(secondTravel.getId(), "third-image")));

        List<TravelSummaryDto> summaries = travelService
                .getTravels(null, null, null, null, null, 0, 10)
                .content();

        assertThat(summaries).extracting(TravelSummaryDto::mediaUrl)
                .containsExactly("first-image", "third-image");
        verify(mediaRepository).findTravelMediaByTravelIds(travelIds);
    }

    @Test
    void getTravelsCombinesFiltersAndMapsDestinationCounts() {
        Travel listedTravel = travel(UUID.randomUUID(), "Coastal trip");
        List<UUID> travelIds = List.of(listedTravel.getId());
        when(travelRepository.findAll(
                ArgumentMatchers.<Specification<Travel>>any(),
                any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(listedTravel)));
        when(destinationRepository.countByTravelIds(travelIds))
                .thenReturn(List.of(destinationCount(listedTravel.getId(), 3)));
        when(mediaRepository.findTravelMediaByTravelIds(travelIds))
                .thenReturn(List.of(mediaProjection(listedTravel.getId(), "coast-image")));

        var result = travelService.getTravels(
                "  coast  ",
                TravelStatus.PUBLISHED,
                LocalDate.of(2026, 1, 1),
                LocalDate.of(2026, 1, 10),
                TransportType.FLIGHT,
                1,
                20);

        assertThat(result.content()).singleElement().satisfies(summary -> {
            assertThat(summary.destinationCount()).isEqualTo(3);
            assertThat(summary.mediaUrl()).isEqualTo("coast-image");
        });
        verify(travelRepository).findAll(
                ArgumentMatchers.<Specification<Travel>>any(),
                eq(PageRequest.of(1, 20, Sort.by(Sort.Direction.DESC, "createdAt"))));
        verify(destinationRepository).countByTravelIds(travelIds);
    }

    @Test
    void getTravelsSkipsBatchedLookupsWhenPageIsEmpty() {
        when(travelRepository.findAll(
                ArgumentMatchers.<Specification<Travel>>any(),
                any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));

        var result = travelService.getTravels(" ", null, null, null, null, 0, 10);

        assertThat(result.content()).isEmpty();
        verifyNoInteractions(destinationRepository, mediaRepository);
    }

    @Test
    void getTravelsRejectsInvalidPagingAndDateRanges() {
        assertBadRequest(() -> travelService.getTravels(null, null, null, null, null, -1, 10));
        assertBadRequest(() -> travelService.getTravels(null, null, null, null, null, 0, 0));
        assertBadRequest(() -> travelService.getTravels(null, null, null, null, null, 0, 101));
        assertBadRequest(() -> travelService.getTravels(
                null, null, LocalDate.of(2026, 2, 1), LocalDate.of(2026, 1, 1), null, 0, 10));
        verifyNoInteractions(travelRepository, destinationRepository, mediaRepository);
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
        CreateTravelRequest request = new CreateTravelRequest(
                "  New trip  ", "Description",
                LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 3),
                BigDecimal.valueOf(250), null);
        when(travelRepository.save(any(Travel.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        var response = travelService.create(request, "admin-1");

        assertThat(response.title()).isEqualTo("New trip");
        assertThat(response.status()).isEqualTo(TravelStatus.DRAFT);
        verify(travelRepository)
                .save(org.mockito.ArgumentMatchers.argThat(saved -> saved.getCreatedBy().equals("admin-1")
                        && saved.getDiscountPercent().compareTo(BigDecimal.ZERO) == 0));
        verify(travelGraphService).syncTravel(org.mockito.ArgumentMatchers.argThat(saved ->
                saved.getTitle().equals("New trip")));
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
        when(travelRepository.save(existing)).thenReturn(existing);

        var response = travelService.update(travelId.toString(), request, "admin-2");

        assertThat(response.title()).isEqualTo("Updated title");
        assertThat(existing.getDescription()).isEqualTo("Updated description");
        assertThat(existing.getUpdatedBy()).isEqualTo("admin-2");
        assertThat(response.basePrice()).isEqualByComparingTo("300");
        verify(travelGraphService).syncTravel(existing);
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
    void cancelTravelUpdatesStatusAndRejectsAlreadyCancelledTravel() {
        UUID travelId = UUID.randomUUID();
        Travel travel = travel(travelId, "Trip");
        when(travelRepository.findById(travelId)).thenReturn(Optional.of(travel));

        assertThat(travelService.cancelTravel(travelId.toString(), "admin"))
                .isEqualTo("Travel canceled successfully");
        assertThat(travel.getStatus()).isEqualTo(TravelStatus.CANCELLED);
        assertThat(travel.getUpdatedBy()).isEqualTo("admin");
        verify(travelRepository).save(travel);

        assertBadRequest(() -> travelService.cancelTravel(travelId.toString(), "admin"));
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

        travelService.deleteTravel(travelId, "admin");

        verify(travelRepository).delete(draft);
        verify(travelGraphService).deleteTravel(travelId);

        draft.setStatus(TravelStatus.PUBLISHED);

        assertThrows(ApiException.class,
                () -> travelService.deleteTravel(travelId, "admin"));

        when(travelRepository.findById(travelId))
                .thenReturn(Optional.empty());

        assertNotFound(() -> travelService.deleteTravel(travelId, "admin"));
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

    private static DestinationRepository.TravelCount destinationCount(UUID travelId, long total) {
        return new DestinationRepository.TravelCount() {
            @Override
            public UUID getTravelId() {
                return travelId;
            }

            @Override
            public long getTotal() {
                return total;
            }
        };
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

    private static MediaRepository.TravelMedia mediaProjection(UUID travelId, String url) {
        return new MediaRepository.TravelMedia() {
            @Override
            public UUID getTravelId() {
                return travelId;
            }

            @Override
            public String getMediaUrl() {
                return url;
            }
        };
    }
}
