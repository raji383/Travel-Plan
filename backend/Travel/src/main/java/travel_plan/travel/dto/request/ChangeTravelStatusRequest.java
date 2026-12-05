package travel_plan.travel.dto.request;

import jakarta.validation.constraints.NotNull;
import travel_plan.travel.model.enums.TravelStatus;

public record ChangeTravelStatusRequest(

        @NotNull
        TravelStatus status

) {}