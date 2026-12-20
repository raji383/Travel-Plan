package travel_plan.travel.dto.response;

import java.util.UUID;

public record TravelSuggestionDto(UUID id, String title, Type type) {
    public enum Type { TRAVEL, DESTINATION }
}
