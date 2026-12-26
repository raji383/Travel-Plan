package travel_plan.feedback.dto.events;

import java.time.Instant;
import java.util.UUID;

/**
 * Common envelope contract shared by every event published by the Feedback
 * service.
 */
public interface EventEnvelope {

    UUID eventId();

    String eventType();

    Instant occurredAt();
}
