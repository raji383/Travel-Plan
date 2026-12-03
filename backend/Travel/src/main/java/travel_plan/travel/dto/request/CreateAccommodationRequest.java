package travel_plan.travel.dto.request;

import java.math.BigDecimal;
import java.time.LocalDate;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

public record CreateAccommodationRequest(
                @NotBlank @Size(max = 150) String name,
                @Size(max = 250) String address,
                LocalDate checkIn,
                LocalDate checkOut,
                @NotNull @PositiveOrZero BigDecimal price) {

        @AssertTrue(message = "Check-out date must be after check-in date")
        public boolean isValidCheckOutDate() {
                return checkIn == null || checkOut == null || checkOut.isAfter(checkIn);
        }
}
