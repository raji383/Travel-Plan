package travel_plan.travel.dto.response;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import travel_plan.travel.model.enums.TravelStatus;

public record TravelDetailResponse(
        UUID id,
        String title,
        String description,
        LocalDate startDate,
        LocalDate endDate,
        long durationInDays,
        BigDecimal basePrice,
        BigDecimal discountPercent,
        BigDecimal finalPrice,
        String currency,
        TravelStatus status,
        List<MediaResponse> images,
        List<DestinationResponse> destinations,
        List<TransportationResponse> transportations,
        String createdBy,
        String updatedBy,
        Instant createdAt,
        Instant updatedAt
) {}
