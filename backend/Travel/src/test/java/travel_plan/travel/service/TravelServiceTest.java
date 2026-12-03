package travel_plan.travel.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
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
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;

import travel_plan.travel.dto.response.MediaResponse;
import travel_plan.travel.dto.response.TravelDetailResponse;
import travel_plan.travel.dto.response.TravelSummaryDto;
import travel_plan.travel.mapper.TravelMapper;
import travel_plan.travel.model.Media;
import travel_plan.travel.model.Travel;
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

    private static Travel travel(UUID id, String title) {
        Travel travel = new Travel();
        travel.setId(id);
        travel.setTitle(title);
        travel.setStartDate(LocalDate.of(2026, 1, 1));
        travel.setEndDate(LocalDate.of(2026, 1, 2));
        travel.setBasePrice(BigDecimal.valueOf(100));
        return travel;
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
