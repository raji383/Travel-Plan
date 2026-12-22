package travel_plan.travel.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
import travel_plan.travel.dto.request.CreateTravelRequest;
import travel_plan.travel.dto.request.UpdateDiscountRequest;
import travel_plan.travel.dto.request.UpdateTravelRequest;
import travel_plan.travel.dto.response.DiscountResponse;
import travel_plan.travel.dto.response.PageResponse;
import travel_plan.travel.dto.response.PopularDestinationResponse;
import travel_plan.travel.dto.response.TravelDetailResponse;
import travel_plan.travel.dto.response.TravelResponse;
import travel_plan.travel.dto.response.TravelSummaryDto;
import travel_plan.travel.dto.response.TravelSuggestionDto;
import travel_plan.travel.exceptions.ApiException;
import travel_plan.travel.mapper.TravelMapper;
import travel_plan.travel.model.Accommodation;
import travel_plan.travel.model.Activity;
import travel_plan.travel.model.Transportation;
import travel_plan.travel.model.Travel;
import travel_plan.travel.model.enums.TransportType;
import travel_plan.travel.model.enums.TravelStatus;
import travel_plan.travel.repository.MediaRepository;
import travel_plan.travel.repository.TravelRepository;
import travel_plan.travel.search.event.TravelDeletedEvent;
import travel_plan.travel.search.event.TravelIndexingEvent;
import travel_plan.travel.search.service.TravelSearchService;

@Service
@RequiredArgsConstructor
public class TravelService {
        private final TravelRepository travelRepository;
        private final TravelMapper travelMapper;
        private final MediaRepository mediaRepository;
        private final TravelGraphService travelGraphService;
        private final ApplicationEventPublisher eventPublisher;
        private final TravelSearchService travelSearchService;

        @Transactional
        public int archiveEndedTravels(LocalDate today) {
                List<Travel> endedTravels = travelRepository.findByStatusAndEndDateLessThanEqual(
                                TravelStatus.PUBLISHED, today);
                for (Travel travel : endedTravels) {
                        travel.setStatus(TravelStatus.ARCHIVED);
                        travel.setUpdatedBy("system");
                        eventPublisher.publishEvent(new TravelIndexingEvent(travel.getId()));
                }
                return endedTravels.size();
        }

        @Transactional(readOnly = true)
        public PageResponse<TravelSummaryDto> getTravels(
                        String q, TravelStatus status, LocalDate startDate, LocalDate endDate,
                        TransportType transportType, int page, int size) {
                return travelSearchService.search(q, status, startDate, endDate, transportType, page, size);
        }

        @Transactional(readOnly = true)
        public PageResponse<TravelSummaryDto> getTravels(
                        String q,
                        TravelStatus status,
                        LocalDate startDate,
                        LocalDate endDate,
                        TransportType transportType,
                        java.math.BigDecimal minPrice,
                        java.math.BigDecimal maxPrice,
                        String sort,
                        int page,
                        int size) {
                return travelSearchService.search(q, status, startDate, endDate,
                                transportType, minPrice, maxPrice, sort, page, size);
        }

        @Transactional(readOnly = true)
        public List<TravelSuggestionDto> getSuggestions(String q) {
                return travelSearchService.suggest(q);
        }

        @Transactional(readOnly = true)
        public TravelDetailResponse getById(UUID id) {
                Travel travel = travelRepository.findDetailById(id)
                                .orElseThrow(() -> ApiException.notFound("Travel not found"));
                return travelMapper.toDetailResponse(
                                travel,
                                mediaRepository.findByTravelIdOrderByIdAsc(travel.getId()));
        }

        @Transactional(readOnly = true)
        public List<PopularDestinationResponse> getPopularDestinations() {
                return travelGraphService.getPopularDestinations();
        }

        @Transactional
        public TravelResponse create(CreateTravelRequest request, String adminId) {
                Travel travel = travelMapper.toEntity(request);
                travel.setStatus(TravelStatus.DRAFT);
                travel.setCreatedBy(adminId);
                Travel savedTravel = travelRepository.save(travel);
                travelGraphService.syncTravel(savedTravel);
                eventPublisher.publishEvent(new TravelIndexingEvent(savedTravel.getId()));
                return travelMapper.toResponse(savedTravel);
        }

        @Transactional
        public TravelResponse update(String id, UpdateTravelRequest request, String adminId) {
                Travel travel = travelRepository.findById(UUID.fromString(id))
                                .orElseThrow(() -> ApiException.notFound("Travel not found with id: " + id));
                travelMapper.updateEntity(travel, request);
                travel.setUpdatedBy(adminId);
                Travel updatedTravel = travelRepository.save(travel);
                travelGraphService.syncTravel(updatedTravel);
                eventPublisher.publishEvent(new TravelIndexingEvent(updatedTravel.getId()));
                return travelMapper.toResponse(updatedTravel);
        }

        @Transactional
        public String cancelTravel(String id, String adminId) {
                Travel travel = travelRepository.findById(UUID.fromString(id))
                                .orElseThrow(() -> ApiException.notFound("Travel not found with id: " + id));
                if (travel.getStatus() == TravelStatus.CANCELLED) {
                        throw ApiException.badRequest("Travel is already cancelled");
                }
                travel.setStatus(TravelStatus.CANCELLED);
                travel.setUpdatedBy(adminId);
                travelRepository.save(travel);
                eventPublisher.publishEvent(new TravelIndexingEvent(travel.getId()));
                return "Travel canceled successfully";
        }

        @Transactional
        public DiscountResponse discountTravel(String id, String adminId, UpdateDiscountRequest request) {
                Travel travel = travelRepository.findById(UUID.fromString(id))
                                .orElseThrow(() -> ApiException.notFound("Travel not found with id: " + id));

                travel.setDiscountPercent(request.discountPercent());
                travel.setUpdatedBy(adminId);
                Travel updatedTravel = travelRepository.save(travel);
                eventPublisher.publishEvent(new TravelIndexingEvent(updatedTravel.getId()));
                return new DiscountResponse(updatedTravel.getBasePrice(), updatedTravel.getDiscountPercent(),
                                updatedTravel.getFinalPrice());
        }

        @Transactional
        public void changeStatus(
                        UUID id,
                        String adminId,
                        TravelStatus nextStatus) {

                Travel travel = travelRepository.findByIdForUpdate(id)
                                .orElseThrow(() -> ApiException.notFound("Travel not found with id: " + id));

                if (!travel.getStatus().canMoveTo(nextStatus)) {
                        throw ApiException.badRequest(
                                        "Cannot move from " + travel.getStatus() + " to " + nextStatus);
                }
                if (nextStatus == TravelStatus.PUBLISHED) {
                        validateReadyToPublish(travel);
                }
                travel.setStatus(nextStatus);
                travel.setUpdatedBy(adminId);
                eventPublisher.publishEvent(new TravelIndexingEvent(travel.getId()));
        }

        private void validateReadyToPublish(Travel travel) {
                if (travel.getDestinations().isEmpty()) {
                        throw ApiException.badRequest("Add at least one destination before publishing");
                }

                BigDecimal transportationTotal = travel.getTransportations().stream()
                                .map(Transportation::getPrice)
                                .reduce(BigDecimal.ZERO, BigDecimal::add);

                BigDecimal accommodationTotal = travel.getDestinations().stream()
                                .flatMap(d -> d.getAccommodations().stream())
                                .map(Accommodation::getPrice)
                                .reduce(BigDecimal.ZERO, BigDecimal::add);

                BigDecimal includedActivitiesTotal = travel.getDestinations().stream()
                                .flatMap(d -> d.getActivities().stream())
                                .filter(a -> !a.isOptional())
                                .map(Activity::getPrice)
                                .reduce(BigDecimal.ZERO, BigDecimal::add);

                BigDecimal includedCosts = transportationTotal
                                .add(accommodationTotal)
                                .add(includedActivitiesTotal);

                if (includedCosts.compareTo(travel.getFinalPrice()) > 0) {
                        throw ApiException.conflict("Included costs (" + includedCosts
                                        + ") exceed the selling price (" + travel.getFinalPrice() + ")");
                }
        }

        @Transactional
        public void deleteTravel(UUID id) {
                Travel travel = travelRepository.findById(id)
                                .orElseThrow(() -> ApiException.notFound("Travel not found with id: " + id));

                if (travel.getStatus() != TravelStatus.DRAFT) {
                        throw ApiException.forbidden(
                                        "Only draft travels can be deleted");
                }

                travelRepository.delete(travel);
                travelGraphService.deleteTravel(id);
                eventPublisher.publishEvent(new TravelDeletedEvent(id));
        }
}
