package travel_plan.travel.dto.request;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import travel_plan.travel.model.enums.TransportType;

public record CreateTransportationRequest(
        @NotNull TransportType type,
        @NotBlank String origin,
        @NotBlank String destination,
        LocalDateTime departureTime,
        LocalDateTime arrivalTime,
        @NotNull @PositiveOrZero BigDecimal price) {}