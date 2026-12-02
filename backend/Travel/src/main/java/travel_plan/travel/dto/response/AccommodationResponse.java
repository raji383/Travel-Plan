package travel_plan.travel.dto.response;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public record AccommodationResponse(
        UUID id,
        String name,
        String address,
        LocalDate checkIn,
        LocalDate checkOut,
        BigDecimal price) {

}
