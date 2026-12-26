package travel_plan.travel.service;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

import org.springframework.stereotype.Service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;

import lombok.RequiredArgsConstructor;
import travel_plan.travel.dto.events.TravelDeletedEvent;
import travel_plan.travel.dto.events.TravelUpsertedEvent;
import travel_plan.travel.dto.events.TravelUpsertedEvent.ActivityData;
import travel_plan.travel.dto.events.TravelUpsertedEvent.DestinationData;
import travel_plan.travel.model.Activity;
import travel_plan.travel.model.Destination;
import travel_plan.travel.model.OutboxEvent;
import travel_plan.travel.model.Transportation;
import travel_plan.travel.model.Travel;
import travel_plan.travel.repository.OutboxEventRepository;

/**
 * Creates transactional outbox rows for travel mutations. Callers must invoke
 * these methods inside the same transaction as the business change so both
 * commit or roll back together.
 */
@Service
@RequiredArgsConstructor
public class TravelEventOutboxService {

    private final OutboxEventRepository outboxEventRepository;
    private final ObjectMapper objectMapper;
    private final Clock clock;

    public OutboxEvent enqueueUpsert(Travel travel) {
        if (travel == null || travel.getId() == null) {
            throw new IllegalArgumentException("Travel must be persisted before enqueueing an outbox event");
        }
        UUID eventId = UUID.randomUUID();
        Instant occurredAt = clock.instant();
        TravelUpsertedEvent event = toUpsertEvent(travel, eventId, occurredAt);
        return enqueue(eventId, travel.getId(), OutboxEvent.EVENT_TYPE_UPSERTED, event, occurredAt);
    }

    public OutboxEvent enqueueDelete(UUID travelId) {
        if (travelId == null) {
            throw new IllegalArgumentException("Travel id is required for a delete outbox event");
        }
        UUID eventId = UUID.randomUUID();
        Instant occurredAt = clock.instant();
        TravelDeletedEvent event = new TravelDeletedEvent(
                eventId,
                OutboxEvent.EVENT_TYPE_DELETED,
                occurredAt,
                travelId);
        return enqueue(eventId, travelId, OutboxEvent.EVENT_TYPE_DELETED, event, occurredAt);
    }

    public OutboxEvent enqueueSubscriptionEvent(
            UUID subscriptionId,
            String eventType,
            Object event) {
        if (subscriptionId == null) {
            throw new IllegalArgumentException("Subscription id is required for a subscription outbox event");
        }
        UUID eventId = UUID.randomUUID();
        Instant occurredAt = clock.instant();
        return enqueue(eventId, subscriptionId, eventType, event, occurredAt);
    }

    public TravelUpsertedEvent toUpsertEvent(Travel travel, UUID eventId, Instant occurredAt) {
        List<DestinationData> destinations = safeList(travel.getDestinations()).stream()
                .filter(Objects::nonNull)
                .sorted(Comparator.comparingInt(Destination::getPosition))
                .map(destination -> new DestinationData(
                        destination.getCity(),
                        destination.getCountry(),
                        destination.getPosition(),
                        safeList(destination.getActivities()).stream()
                                .filter(Objects::nonNull)
                                .map(activity -> new ActivityData(
                                        activity.getName(),
                                        activity.getPrice(),
                                        activity.isOptional()))
                                .toList()))
                .toList();

        List<String> transportTypes = safeList(travel.getTransportations()).stream()
                .filter(Objects::nonNull)
                .map(Transportation::getType)
                .filter(Objects::nonNull)
                .map(Enum::name)
                .distinct()
                .toList();

        return new TravelUpsertedEvent(
                eventId,
                OutboxEvent.EVENT_TYPE_UPSERTED,
                occurredAt,
                travel.getId(),
                travel.getTitle(),
                travel.getStatus() == null ? null : travel.getStatus().name(),
                travel.getStartDate(),
                travel.getEndDate(),
                finalPrice(travel),
                travel.getCurrency(),
                durationDays(travel),
                destinations,
                transportTypes);
    }

    private OutboxEvent enqueue(
            UUID eventId,
            UUID travelId,
            String eventType,
            Object event,
            Instant occurredAt) {
        String payload;
        try {
            payload = objectMapper.writeValueAsString(event);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException(
                    "Failed to serialize " + eventType + " event " + eventId, exception);
        }
        return outboxEventRepository.save(OutboxEvent.pending(
                eventId,
                travelId,
                eventType,
                payload,
                occurredAt));
    }

    private static BigDecimal finalPrice(Travel travel) {
        if (travel.getBasePrice() == null) {
            return null;
        }
        return travel.getFinalPrice();
    }

    private static long durationDays(Travel travel) {
        if (travel.getStartDate() == null || travel.getEndDate() == null) {
            return 0;
        }
        return travel.getDurationInDays();
    }

    private static <T> List<T> safeList(List<T> values) {
        return values == null ? List.of() : values;
    }
}
