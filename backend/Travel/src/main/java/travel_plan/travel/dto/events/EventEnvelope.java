package travel_plan.travel.dto.events;

import java.time.Instant;
import java.util.UUID;

/**
 * Common envelope contract shared by every event published by the Travel
 * service. The outbox uses these values directly so the stored event id and
 * the serialized payload can never diverge.
 */
public interface EventEnvelope {

    UUID eventId();

    String eventType();

    Instant occurredAt();
}
