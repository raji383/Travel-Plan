package travel_plan.travel.service;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;

import lombok.RequiredArgsConstructor;
import travel_plan.travel.dto.events.EventEnvelope;
import travel_plan.travel.dto.events.TravelDeletedEvent;
import travel_plan.travel.dto.events.TravelIndexEvent;
import travel_plan.travel.dto.events.TravelUpsertedEvent;
import travel_plan.travel.dto.events.TravelUpsertedEvent.ActivityData;
import travel_plan.travel.dto.events.TravelUpsertedEvent.DestinationData;
import travel_plan.travel.model.Destination;
import travel_plan.travel.model.OutboxEvent;
import travel_plan.travel.model.Transportation;
import travel_plan.travel.model.Travel;
import travel_plan.travel.repository.OutboxEventRepository;
import travel_plan.travel.search.TravelIndexDocumentMapper;


@Service
public class TravelEventOutboxService {

    private final OutboxEventRepository outboxEventRepository;
    private final ObjectMapper objectMapper;
    private final Clock clock;
    private final TravelIndexDocumentMapper travelIndexDocumentMapper;

    public TravelEventOutboxService(
            OutboxEventRepository outboxEventRepository,
            ObjectMapper objectMapper,
            Clock clock) {
        this(outboxEventRepository, objectMapper, clock, new TravelIndexDocumentMapper());
    }

    @Autowired
    public TravelEventOutboxService(
            OutboxEventRepository outboxEventRepository,
            ObjectMapper objectMapper,
            Clock clock,
            TravelIndexDocumentMapper travelIndexDocumentMapper) {
        this.outboxEventRepository = outboxEventRepository;
        this.objectMapper = objectMapper;
        this.clock = clock;
        this.travelIndexDocumentMapper = travelIndexDocumentMapper == null
                ? new TravelIndexDocumentMapper() : travelIndexDocumentMapper;
    }

    public OutboxEvent enqueueUpsert(Travel travel) {
        if (travel == null || travel.getId() == null) {
            throw new IllegalArgumentException("Travel must be persisted before enqueueing an outbox event");
        }
        UUID eventId = UUID.randomUUID();
        Instant occurredAt = clock.instant();
        TravelUpsertedEvent event = toUpsertEvent(travel, eventId, occurredAt);
        OutboxEvent recommendationEvent = enqueue(
                eventId, travel.getId(), OutboxEvent.EVENT_TYPE_UPSERTED, event, occurredAt);
        enqueueSearchIndexUpsert(travel);
        return recommendationEvent;
    }

    public OutboxEvent enqueueSearchIndexUpsert(Travel travel) {
        if (travel == null || travel.getId() == null) {
            throw new IllegalArgumentException("Travel must be persisted before enqueueing a search index event");
        }
        UUID eventId = UUID.randomUUID();
        Instant occurredAt = clock.instant();
        TravelIndexEvent event = new TravelIndexEvent(
                eventId,
                OutboxEvent.EVENT_TYPE_INDEX_UPSERTED,
                occurredAt,
                travel.getId(),
                travelIndexDocumentMapper.toDocument(travel));
        return enqueue(
                eventId, travel.getId(), OutboxEvent.EVENT_TYPE_INDEX_UPSERTED, event, occurredAt);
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
        OutboxEvent recommendationEvent = enqueue(
                eventId, travelId, OutboxEvent.EVENT_TYPE_DELETED, event, occurredAt);
        enqueueSearchIndexDelete(travelId);
        return recommendationEvent;
    }

    public OutboxEvent enqueueSearchIndexDelete(UUID travelId) {
        if (travelId == null) {
            throw new IllegalArgumentException("Travel id is required for a search index delete event");
        }
        UUID eventId = UUID.randomUUID();
        Instant occurredAt = clock.instant();
        TravelIndexEvent event = new TravelIndexEvent(
                eventId,
                OutboxEvent.EVENT_TYPE_INDEX_DELETED,
                occurredAt,
                travelId,
                null);
        return enqueue(
                eventId, travelId, OutboxEvent.EVENT_TYPE_INDEX_DELETED, event, occurredAt);
    }

    public OutboxEvent enqueueSubscriptionEvent(
            UUID subscriptionId,
            String eventType,
            Object event) {
        if (subscriptionId == null) {
            throw new IllegalArgumentException("Subscription id is required for a subscription outbox event");
        }
        if (!(event instanceof EventEnvelope envelope)) {
            throw new IllegalArgumentException(
                    "Subscription event must implement EventEnvelope and carry eventId/eventType/occurredAt");
        }
        if (!Objects.equals(eventType, envelope.eventType())) {
            throw new IllegalArgumentException(
                    "Outbox event type " + eventType + " does not match payload event type "
                            + envelope.eventType());
        }
        if (envelope.eventId() == null) {
            throw new IllegalArgumentException("Subscription event id is required");
        }
        if (envelope.occurredAt() == null) {
            throw new IllegalArgumentException("Subscription event occurredAt is required");
        }
        return enqueue(
                envelope.eventId(),
                subscriptionId,
                eventType,
                event,
                envelope.occurredAt());
    }

    public OutboxEvent enqueueSubscriptionEvent(UUID subscriptionId, EventEnvelope event) {
        if (event == null) {
            throw new IllegalArgumentException("Subscription event is required");
        }
        return enqueueSubscriptionEvent(subscriptionId, event.eventType(), event);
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
            UUID aggregateId,
            String eventType,
            Object event,
            Instant occurredAt) {
        if (eventId == null) {
            throw new IllegalArgumentException("Event id is required");
        }
        if (occurredAt == null) {
            throw new IllegalArgumentException("Event occurredAt is required");
        }
        String payload;
        try {
            payload = objectMapper.writeValueAsString(event);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException(
                    "Failed to serialize " + eventType + " event " + eventId, exception);
        }
        return outboxEventRepository.save(OutboxEvent.pending(
                eventId,
                aggregateId,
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
