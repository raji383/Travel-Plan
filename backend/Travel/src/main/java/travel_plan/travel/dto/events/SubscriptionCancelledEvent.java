package travel_plan.travel.dto.events;

import java.util.UUID;

public record SubscriptionCancelledEvent(UUID subscriptionId, UUID travelId, String travelerId,
                                         String paymentId, boolean refundNeeded) {}