package travel_plan.travel.dto.request;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import travel_plan.travel.model.enums.TransportType;

public record UpdateTransportationRequest(
        @NotNull TransportType type,
        @NotBlank @Size(max = 100) String origin,
        @NotBlank @Size(max = 100) String destination,
        LocalDateTime departureTime,
        LocalDateTime arrivalTime,
        @NotNull @PositiveOrZero @Digits(integer = 10, fraction = 2) BigDecimal price) {

    @AssertTrue(message = "Arrival time must not be before departure time")
    public boolean isValidTimeRange() {
        return departureTime == null || arrivalTime == null || !arrivalTime.isBefore(departureTime);
    }

    @AssertTrue(message = "Origin and destination must be different")
    public boolean isValidLocations() {
        return origin == null || destination == null
                || !origin.trim().equalsIgnoreCase(destination.trim());
    }
}