package travel_plan.search.dto.response;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import travel_plan.search.model.enums.TravelStatus;

public record TravelSummaryDto(
        UUID id,
        String title,
        LocalDate startDate,
        LocalDate endDate,
        BigDecimal basePrice,
        BigDecimal discountPercent,
        TravelStatus status,
        long destinationCount,
        String mediaUrl) {
}
