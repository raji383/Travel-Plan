package travel_plan.travel.dto.request;

import java.time.LocalDate;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.PositiveOrZero;

public record CreateDestinationRequest(
        @NotBlank String city,
        @NotBlank String country,
        LocalDate arrivalDate,
        LocalDate departureDate,
        @PositiveOrZero int position) {}
