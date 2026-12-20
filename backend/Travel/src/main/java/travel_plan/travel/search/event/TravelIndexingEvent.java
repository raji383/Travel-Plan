package travel_plan.travel.search.event;

import java.util.UUID;

public record TravelIndexingEvent(UUID travelId) {
}