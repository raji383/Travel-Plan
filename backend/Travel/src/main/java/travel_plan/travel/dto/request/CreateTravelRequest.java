package travel_plan.travel.dto.request;

import java.math.BigDecimal;
import java.time.LocalDate;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

public record CreateTravelRequest(

        @NotBlank @Size(max = 150) String title,

        @Size(max = 5000) String description,

        @NotNull LocalDate startDate,

        @NotNull LocalDate endDate,

        @NotNull @PositiveOrZero @Digits(integer = 10, fraction = 2) BigDecimal basePrice,

        @DecimalMin("0.0") @DecimalMax("100.0") BigDecimal discountPercent) {
    @AssertTrue(message = "endDate must not be before startDate")
    public boolean isDateRangeValid() {
        return startDate == null || endDate == null || !endDate.isBefore(startDate);
    }
}