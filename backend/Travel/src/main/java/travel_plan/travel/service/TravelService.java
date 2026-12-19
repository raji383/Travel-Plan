package travel_plan.travel.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.AllArgsConstructor;
import travel_plan.travel.dto.request.CreateTravelRequest;
import travel_plan.travel.dto.request.UpdateDiscountRequest;
import travel_plan.travel.dto.request.UpdateTravelRequest;
import travel_plan.travel.dto.response.DiscountResponse;
import travel_plan.travel.dto.response.PageResponse;
import travel_plan.travel.dto.response.PopularDestinationResponse;
import travel_plan.travel.dto.response.TravelDetailResponse;
import travel_plan.travel.dto.response.TravelResponse;
import travel_plan.travel.dto.response.TravelSummaryDto;
import travel_plan.travel.exceptions.ApiException;
import travel_plan.travel.mapper.TravelMapper;
import travel_plan.travel.model.Accommodation;
import travel_plan.travel.model.Activity;
import travel_plan.travel.model.Transportation;
import travel_plan.travel.model.Travel;
import travel_plan.travel.model.enums.TransportType;
import travel_plan.travel.model.enums.TravelStatus;
import travel_plan.travel.repository.DestinationRepository;
import travel_plan.travel.repository.MediaRepository;
import travel_plan.travel.repository.TravelRepository;
import travel_plan.travel.search.event.TravelIndexingEvent;
import travel_plan.travel.specification.TravelSpecification;

@Service
@AllArgsConstructor
public class TravelService {
        private final TravelRepository travelRepository;
        private final DestinationRepository destinationRepository;
        private final TravelMapper travelMapper;
        private final MediaRepository mediaRepository;
        private final TravelGraphService travelGraphService;
        private final ApplicationEventPublisher eventPublisher;

        @Transactional(readOnly = true)
        public PageResponse<TravelSummaryDto> getTravels(
                        String q,
                        TravelStatus status,
                        LocalDate startDate,
                        LocalDate endDate,
                        TransportType transportType,
                        int page,
                        int size) {
                if (page < 0 || size < 1 || size > 100) {
                        throw ApiException.badRequest("Invalid page or size parameters");
                }

                if (startDate != null && endDate != null
                                && startDate.isAfter(endDate)) {
                        throw ApiException.badRequest("Start date cannot be after end date");

                }
                Specification<Travel> spec = (root, query, cb) -> cb.conjunction();

                if (q != null && !q.isBlank()) {
                        spec = spec.and(
                                        TravelSpecification.hasKeyword(q.trim()));
                }

                if (status != null) {
                        spec = spec.and(
                                        TravelSpecification.hasStatus(status));
                }

                if (startDate != null) {
                        spec = spec.and(
                                        TravelSpecification.startsAfterOrOn(startDate));
                }

                if (endDate != null) {
                        spec = spec.and(
                                        TravelSpecification.endsBeforeOrOn(endDate));
                }

                if (transportType != null) {
                        spec = spec.and(
                                        TravelSpecification.hasTransportType(transportType));
                }

                Pageable pageable = PageRequest.of(
                                page,
                                size,
                                Sort.by(Sort.Direction.DESC, "createdAt"));

                Page<Travel> travelPage = travelRepository.findAll(spec, pageable);
                List<UUID> ids = travelPage.getContent().stream().map(Travel::getId).toList();
                Map<UUID, Long> counts = ids.isEmpty()
                                ? Map.of()
                                : destinationRepository.countByTravelIds(ids).stream()
                                                .collect(Collectors.toMap(
                                                                DestinationRepository.TravelCount::getTravelId,
                                                                DestinationRepository.TravelCount::getTotal));
                Map<UUID, String> mediaUrls = ids.isEmpty()
                                ? Map.of()
                                : mediaRepository.findTravelMediaByTravelIds(ids).stream()
                                                .collect(Collectors.toMap(
                                                                MediaRepository.TravelMedia::getTravelId,
                                                                MediaRepository.TravelMedia::getMediaUrl,
                                                                (first, ignored) -> first));

                Page<TravelSummaryDto> dtoPage = travelPage.map(travel -> new TravelSummaryDto(
                                travel.getId(),
                                travel.getTitle(),
                                travel.getStartDate(),
                                travel.getEndDate(),
                                travel.getBasePrice(),
                                travel.getDiscountPercent(),
                                travel.getStatus(),
                                counts.getOrDefault(travel.getId(), 0L),
                                mediaUrls.get(travel.getId())));

                return PageResponse.from(dtoPage);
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
                // add entityManager.persist(travel); // Persist the travel entity to generate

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
                return "Travel canceled successfully";
        }

        @Transactional
        public DiscountResponse discountTravel(String id, String adminId, UpdateDiscountRequest request) {
                Travel travel = travelRepository.findById(UUID.fromString(id))
                                .orElseThrow(() -> ApiException.notFound("Travel not found with id: " + id));

                travel.setDiscountPercent(request.discountPercent());
                travel.setUpdatedBy(adminId);
                Travel updatedTravel = travelRepository.save(travel);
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
        public void deleteTravel(UUID id, String adminId) {
                Travel travel = travelRepository.findById(id)
                                .orElseThrow(() -> ApiException.notFound("Travel not found with id: " + id));

                if (travel.getStatus() != TravelStatus.DRAFT) {
                        throw ApiException.forbidden(
                                        "Only draft travels can be deleted");
                }

                travelRepository.delete(travel);
                travelGraphService.deleteTravel(id);
        }
}
