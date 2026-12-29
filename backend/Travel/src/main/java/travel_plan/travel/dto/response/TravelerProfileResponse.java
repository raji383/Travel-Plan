package travel_plan.travel.dto.response;

import java.util.List;

public record TravelerProfileResponse(
        String username, String lastName, List<TravelerParticipationResponse> participationHistory) {}
