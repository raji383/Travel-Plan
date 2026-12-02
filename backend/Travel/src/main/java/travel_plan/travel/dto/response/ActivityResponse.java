package travel_plan.travel.dto.response;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public record ActivityResponse(
        UUID id,
        String name,
        String description,
        LocalDate activityDate,
        BigDecimal price,
        boolean optional
) {}