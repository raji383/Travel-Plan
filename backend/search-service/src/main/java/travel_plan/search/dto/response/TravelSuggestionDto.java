package travel_plan.search.dto.response;

import java.util.UUID;

public record TravelSuggestionDto(
        UUID id,
        String title,
        Type type) {

    public enum Type {
        TRAVEL,
        DESTINATION
    }
}
