package travel_plan.travel.dto.response;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import travel_plan.travel.model.enums.TravelStatus;

public record TravelResponse(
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
        Instant createdAt,
        Instant updatedAt
) {}