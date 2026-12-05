package travel_plan.travel.dto.response;

import java.math.BigDecimal;

public record DiscountResponse(
        BigDecimal basePrice,
        BigDecimal discountPercent,
        BigDecimal finalPrice) {
}