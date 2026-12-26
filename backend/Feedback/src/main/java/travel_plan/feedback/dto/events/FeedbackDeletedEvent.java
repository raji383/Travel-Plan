package travel_plan.feedback.dto.events;

import java.time.Instant;
import java.util.UUID;

public record FeedbackDeletedEvent(
        UUID eventId,
        String eventType,
        Instant occurredAt,
        UUID feedbackId,
        UUID travelId,
        UUID subscriptionId,
        String travelerId
) implements EventEnvelope {}
