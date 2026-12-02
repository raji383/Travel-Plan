package travel_plan.travel.dto.request;

import java.math.BigDecimal;
import java.time.LocalDate;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

public record CreateActivityRequest(
        @NotBlank String name,
        String description,
        LocalDate activityDate,
        @NotNull @PositiveOrZero BigDecimal price,
        boolean optional) {}