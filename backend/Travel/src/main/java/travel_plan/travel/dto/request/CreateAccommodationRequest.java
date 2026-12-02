package travel_plan.travel.dto.request;

import java.math.BigDecimal;
import java.time.LocalDate;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

public record CreateAccommodationRequest(
        @NotBlank String name,
        String address,
        LocalDate checkIn,
        LocalDate checkOut,
        @NotNull @PositiveOrZero BigDecimal price) {}
