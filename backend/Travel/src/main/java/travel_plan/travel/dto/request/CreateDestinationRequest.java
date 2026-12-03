package travel_plan.travel.dto.request;

import java.time.LocalDate;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

public record CreateDestinationRequest(

        @NotBlank
        @Size(max = 100)
        String city,

        @NotBlank
        @Size(max = 100)
        String country,

        LocalDate arrivalDate,

        LocalDate departureDate,

        @PositiveOrZero
        Integer position

) {
    @AssertTrue(message = "Departure date must be after or equal to arrival date")
    public boolean isValidDateRange() {
        return arrivalDate == null
                || departureDate == null
                || !departureDate.isBefore(arrivalDate);
    }
}