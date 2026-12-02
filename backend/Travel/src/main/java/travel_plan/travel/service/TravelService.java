package travel_plan.travel.service;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.AllArgsConstructor;
import travel_plan.travel.dto.request.CreateTravelRequest;
import travel_plan.travel.dto.response.PageResponse;
import travel_plan.travel.dto.response.TravelResponse;
import travel_plan.travel.dto.response.TravelSummaryDto;
import travel_plan.travel.mapper.TravelMapper;
import travel_plan.travel.model.Travel;
import travel_plan.travel.model.enums.TransportType;
import travel_plan.travel.model.enums.TravelStatus;
import travel_plan.travel.repository.DestinationRepository;
import travel_plan.travel.repository.TravelRepository;
import travel_plan.travel.specification.TravelSpecification;

@Service
@AllArgsConstructor
public class TravelService {
        private final TravelRepository travelRepository;
        private final DestinationRepository destinationRepository;
        private final TravelMapper travelMapper;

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
                        throw new IllegalArgumentException("Invalid pagination parameters");
                }

                if (startDate != null && endDate != null
                                && startDate.isAfter(endDate)) {
                        throw new IllegalArgumentException(
                                        "Start date cannot be after end date");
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

                Page<TravelSummaryDto> dtoPage = travelPage.map(travel -> new TravelSummaryDto(
                                travel.getId(),
                                travel.getTitle(),
                                travel.getStartDate(),
                                travel.getEndDate(),
                                travel.getBasePrice(),
                                travel.getDiscountPercent(),
                                travel.getStatus(),
                                counts.getOrDefault(travel.getId(), 0L)));

                return PageResponse.from(dtoPage);
        }

        @Transactional
        public TravelResponse create(CreateTravelRequest request, String adminId) {
                Travel travel = travelMapper.toEntity(request);
                travel.setStatus(TravelStatus.DRAFT);
                travel.setCreatedBy(adminId);
                return travelMapper.toResponse(travelRepository.save(travel));
        }

}
