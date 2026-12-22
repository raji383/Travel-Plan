package travel_plan.travel.dto.events;

import java.util.UUID;

public record SubscriptionConfirmedEvent(UUID subscriptionId, UUID travelId, String travelerId) {}
