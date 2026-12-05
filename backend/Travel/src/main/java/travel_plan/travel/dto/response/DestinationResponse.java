package travel_plan.travel.dto.response;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record DestinationResponse(
        UUID id,
        String city,
        String country,
        LocalDate arrivalDate,
        LocalDate departureDate,
        int position,
        List<ActivityResponse> activities,
        List<AccommodationResponse> accommodations) {

}
