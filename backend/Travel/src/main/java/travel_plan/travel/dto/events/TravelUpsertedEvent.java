package travel_plan.travel.dto.events;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Complete travel snapshot consumed by the recommendation service.
 *
 * Keep component names aligned with
 * travel_plan.recommendation.dto.events.TravelUpsertedEvent; Jackson uses
 * record component names as JSON field names.
 */
public record TravelUpsertedEvent(
        UUID eventId,
        String eventType,
        Instant occurredAt,

        UUID travelId,
        String title,
        String status,

        LocalDate startDate,
        LocalDate endDate,

        BigDecimal finalPrice,
        String currency,
        long durationDays,

        List<DestinationData> destinations,
        List<String> transportTypes
) implements EventEnvelope {
    public record DestinationData(
            String city,
            String country,
            int position,
            List<ActivityData> activities
    ) {}

    public record ActivityData(
            String name,
            BigDecimal price,
            boolean optional
    ) {}
}
