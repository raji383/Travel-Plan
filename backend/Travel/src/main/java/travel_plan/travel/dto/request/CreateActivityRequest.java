package travel_plan.travel.dto.request;

import java.math.BigDecimal;
import java.time.LocalDate;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

public record CreateActivityRequest(
                @NotBlank @Size(max = 150) String name,
                @Size(max = 2000) String description,
                LocalDate activityDate,
                @NotNull @PositiveOrZero @Digits(integer = 10, fraction = 2) BigDecimal price,
                boolean optional) {

        @AssertTrue(message = "An optional activity must have a price greater than 0")
        public boolean isValidOptionalPrice() {
                return !optional || price == null || price.signum() > 0;
        }
}