package travel_plan.recommendation.repository;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.neo4j.driver.Driver;
import org.neo4j.driver.Record;
import org.neo4j.driver.TransactionContext;
import org.neo4j.driver.Value;
import org.springframework.stereotype.Repository;

import lombok.RequiredArgsConstructor;
import travel_plan.recommendation.dto.TravelAttributes;
import travel_plan.recommendation.dto.events.TravelUpsertedEvent;
import travel_plan.recommendation.dto.response.PopularDestinationResponse;

@Repository
@RequiredArgsConstructor
public class TravelGraphRepository {

    private static final String MARK_PROCESSED = """
            MERGE (p:ProcessedEvent {id: $eventId})
            ON CREATE SET p.processedAt = $processedAt, p.createdNow = true
            ON MATCH SET p.createdNow = false
            RETURN p.createdNow AS created
            """;

    private static final String READ_SUBSCRIPTION_STATE = """
            OPTIONAL MATCH (s:SubscriptionState {id: $subscriptionId})
            RETURN s.status AS status, s.lastEventAt AS lastEventAt
            """;

    private static final String UPSERT_SUBSCRIPTION_STATE = """
            MERGE (s:SubscriptionState {id: $subscriptionId})
            SET s.status = $status,
                s.lastEventAt = $occurredAt,
                s.lastEventId = $eventId
            """;

    private static final String UPSERT_TRAVEL = """
            MERGE (t:Travel {id: $id})
            SET t.title = $title,
                t.status = $status,
                t.startDate = $startDate,
                t.endDate = $endDate,
                t.finalPrice = $finalPrice,
                t.currency = $currency,
                t.durationDays = $durationDays
            REMOVE t.partial
            """;

    private static final String DELETE_TRAVEL_RELATIONSHIPS = """
            MATCH (t:Travel {id: $id})-[r:VISITS|OFFERS|USES_TRANSPORT]->()
            DELETE r
            """;

    private static final String UPSERT_DESTINATIONS = """
            UNWIND $destinations AS destination
            MATCH (t:Travel {id: $id})
            MERGE (c:City {name: destination.city, country: destination.country})
            MERGE (t)-[v:VISITS]->(c)
            SET v.position = destination.position
            """;

    private static final String UPSERT_ACTIVITIES = """
            UNWIND $activities AS activity
            MATCH (t:Travel {id: $id})
            MERGE (c:City {name: activity.city, country: activity.country})
            MERGE (a:Activity {name: activity.name})
            MERGE (c)-[:HAS_ACTIVITY]->(a)
            MERGE (t)-[o:OFFERS]->(a)
            SET o.price = activity.price,
                o.optional = activity.optional
            """;

    private static final String UPSERT_TRANSPORT_TYPES = """
            UNWIND $transportTypes AS type
            MATCH (t:Travel {id: $id})
            MERGE (tt:TransportType {name: type})
            MERGE (t)-[:USES_TRANSPORT]->(tt)
            """;

    private static final String DELETE_TRAVEL = """
            MATCH (t:Travel {id: $id})
            DETACH DELETE t
            """;

    private static final String UPSERT_PENDING_SUBSCRIPTION = """
            MERGE (tr:Traveler {id: $travelerId})
            MERGE (t:Travel {id: $travelId})
            ON CREATE SET t.partial = true
            MERGE (tr)-[r:SUBSCRIBED_TO {subscriptionId: $subscriptionId}]->(t)
            ON CREATE SET r.subscriptionId = $subscriptionId,
                          r.status = 'PENDING_PAYMENT',
                          r.subscribedAt = $occurredAt,
                          r.lastEventAt = $occurredAt,
                          r.lastEventId = $eventId
            ON MATCH SET r.subscriptionId = $subscriptionId,
                         r.status = CASE WHEN r.status = 'CONFIRMED' THEN 'CONFIRMED'
                                         ELSE 'PENDING_PAYMENT' END,
                         r.subscribedAt = coalesce(r.subscribedAt, $occurredAt),
                         r.lastEventAt = CASE
                             WHEN r.lastEventAt IS NULL OR $occurredAt >= r.lastEventAt
                             THEN $occurredAt ELSE r.lastEventAt END,
                         r.lastEventId = CASE
                             WHEN r.lastEventAt IS NULL OR $occurredAt >= r.lastEventAt
                             THEN $eventId ELSE r.lastEventId END
            """;

    private static final String UPSERT_CONFIRMED_SUBSCRIPTION = """
            MERGE (tr:Traveler {id: $travelerId})
            MERGE (t:Travel {id: $travelId})
            ON CREATE SET t.partial = true
            MERGE (tr)-[r:SUBSCRIBED_TO {subscriptionId: $subscriptionId}]->(t)
            ON CREATE SET r.subscriptionId = $subscriptionId,
                          r.status = 'CONFIRMED',
                          r.subscribedAt = $occurredAt,
                          r.confirmedAt = $occurredAt,
                          r.lastEventAt = $occurredAt,
                          r.lastEventId = $eventId
            ON MATCH SET r.subscriptionId = $subscriptionId,
                         r.status = 'CONFIRMED',
                         r.confirmedAt = coalesce(r.confirmedAt, $occurredAt),
                         r.lastEventAt = CASE
                             WHEN r.lastEventAt IS NULL OR $occurredAt >= r.lastEventAt
                             THEN $occurredAt ELSE r.lastEventAt END,
                         r.lastEventId = CASE
                             WHEN r.lastEventAt IS NULL OR $occurredAt >= r.lastEventAt
                             THEN $eventId ELSE r.lastEventId END
            """;

    private static final String CONVERT_SINGLE_SUBSCRIPTION = """
            MATCH (tr:Traveler {id: $travelerId})-[s:SUBSCRIBED_TO {subscriptionId: $subscriptionId}]->(t:Travel {id: $travelId})
            WHERE s.status = 'CONFIRMED'
              AND t.status = 'ARCHIVED'
              AND t.endDate IS NOT NULL
              AND t.endDate < $today
            MERGE (tr)-[p:PARTICIPATED_IN {subscriptionId: $subscriptionId}]->(t)
            SET p.participatedAt = coalesce(p.participatedAt, $occurredAt),
                p.confirmedAt = coalesce(p.confirmedAt, s.confirmedAt)
            DELETE s
            RETURN count(p) AS converted
            """;

    private static final String CONVERT_CONFIRMED_SUBSCRIPTIONS_FOR_TRAVEL = """
            MATCH (tr:Traveler)-[s:SUBSCRIBED_TO]->(t:Travel {id: $travelId})
            WHERE s.status = 'CONFIRMED'
              AND s.subscriptionId IS NOT NULL
              AND t.status = 'ARCHIVED'
              AND t.endDate IS NOT NULL
              AND t.endDate < $today
            MERGE (tr)-[p:PARTICIPATED_IN {subscriptionId: s.subscriptionId}]->(t)
            SET p.participatedAt = coalesce(p.participatedAt, $participatedAt),
                p.confirmedAt = coalesce(p.confirmedAt, s.confirmedAt)
            WITH s, p
            OPTIONAL MATCH (state:SubscriptionState {id: s.subscriptionId})
            FOREACH (_ IN CASE WHEN state IS NOT NULL THEN [1] ELSE [] END |
                SET state.status = 'COMPLETED',
                    state.lastEventAt = $participatedAt
            )
            DELETE s
            """;

    private static final String RECONCILE_COMPLETED_SUBSCRIPTIONS = """
            MATCH (tr:Traveler)-[s:SUBSCRIBED_TO]->(t:Travel)
            WHERE s.status = 'CONFIRMED'
              AND s.subscriptionId IS NOT NULL
              AND t.status = 'ARCHIVED'
              AND t.endDate IS NOT NULL
              AND t.endDate < $today
            MERGE (tr)-[p:PARTICIPATED_IN {subscriptionId: s.subscriptionId}]->(t)
            SET p.participatedAt = coalesce(p.participatedAt, $participatedAt),
                p.confirmedAt = coalesce(p.confirmedAt, s.confirmedAt)
            WITH s, p
            OPTIONAL MATCH (state:SubscriptionState {id: s.subscriptionId})
            FOREACH (_ IN CASE WHEN state IS NOT NULL THEN [1] ELSE [] END |
                SET state.status = 'COMPLETED',
                    state.lastEventAt = $participatedAt
            )
            DELETE s
            """;

    private static final String DELETE_SUBSCRIPTION_RELATIONSHIP = """
            MATCH (tr:Traveler {id: $travelerId})-[r:SUBSCRIBED_TO]->(t:Travel {id: $travelId})
            WHERE r.subscriptionId = $subscriptionId OR r.subscriptionId IS NULL
            DELETE r
            """;

    private static final String DELETE_PARTICIPATION_RELATIONSHIP = """
            MATCH (tr:Traveler {id: $travelerId})-[p:PARTICIPATED_IN]->(t:Travel {id: $travelId})
            WHERE p.subscriptionId = $subscriptionId
            DELETE p
            """;

    private static final String RATE_TRAVEL = """
            MERGE (tr:Traveler {id: $travelerId})
            MERGE (t:Travel {id: $travelId})
            ON CREATE SET t.partial = true
            MERGE (tr)-[r:RATED]->(t)
            SET r.rating = $rating,
                r.ratedAt = $ratedAt,
                r.feedbackId = $feedbackId
            """;

    private static final String UNRATE_TRAVEL = """
            MATCH (tr:Traveler {id: $travelerId})-[r:RATED]->(t:Travel {id: $travelId})
            WHERE r.feedbackId = $feedbackId
            DELETE r
            """;

    private static final String POPULAR_DESTINATIONS = """
            MATCH (:Travel)-[:VISITS]->(c:City)
            RETURN c.name AS name, count(*) AS total
            ORDER BY total DESC
            LIMIT 5
            """;

    private static final String FIND_CANDIDATES = """
            MATCH (t:Travel)
            WHERE t.status = 'PUBLISHED'
              AND t.partial IS NULL
              AND t.startDate IS NOT NULL
              AND t.startDate >= $today
              AND (t.endDate IS NULL OR t.endDate >= $today)
            CALL {
                WITH t
                OPTIONAL MATCH (t)-[:VISITS]->(c:City)
                RETURN collect(DISTINCT c.name) AS cities,
                       collect(DISTINCT c.country) AS countries
            }
            CALL {
                WITH t
                OPTIONAL MATCH (t)-[:OFFERS]->(a:Activity)
                RETURN collect(DISTINCT a.name) AS activities
            }
            CALL {
                WITH t
                OPTIONAL MATCH (t)-[:USES_TRANSPORT]->(tt:TransportType)
                RETURN collect(DISTINCT tt.name) AS transportTypes
            }
            CALL {
                WITH t
                OPTIONAL MATCH (:Traveler)-[r:RATED]->(t)
                RETURN coalesce(avg(r.rating), 0.0) AS averageRating,
                       count(r) AS ratingCount
            }
            CALL {
                WITH t
                OPTIONAL MATCH (p:Traveler)-[:PARTICIPATED_IN]->(t)
                RETURN count(DISTINCT p) AS participants
            }
            RETURN t.id AS id,
                   t.title AS title,
                   t.status AS status,
                   t.startDate AS startDate,
                   t.endDate AS endDate,
                   t.finalPrice AS finalPrice,
                   t.currency AS currency,
                   t.durationDays AS durationDays,
                   cities,
                   countries,
                   activities,
                   transportTypes,
                   averageRating,
                   ratingCount,
                   participants
            ORDER BY participants DESC, averageRating DESC
            LIMIT $limit
            """;

    private static final String FIND_BY_IDS = """
            MATCH (t:Travel)
            WHERE t.id IN $ids
            CALL {
                WITH t
                OPTIONAL MATCH (t)-[:VISITS]->(c:City)
                RETURN collect(DISTINCT c.name) AS cities,
                       collect(DISTINCT c.country) AS countries
            }
            CALL {
                WITH t
                OPTIONAL MATCH (t)-[:OFFERS]->(a:Activity)
                RETURN collect(DISTINCT a.name) AS activities
            }
            CALL {
                WITH t
                OPTIONAL MATCH (t)-[:USES_TRANSPORT]->(tt:TransportType)
                RETURN collect(DISTINCT tt.name) AS transportTypes
            }
            CALL {
                WITH t
                OPTIONAL MATCH (:Traveler)-[r:RATED]->(t)
                RETURN coalesce(avg(r.rating), 0.0) AS averageRating,
                       count(r) AS ratingCount
            }
            CALL {
                WITH t
                OPTIONAL MATCH (p:Traveler)-[:PARTICIPATED_IN]->(t)
                RETURN count(DISTINCT p) AS participants
            }
            RETURN t.id AS id,
                   t.title AS title,
                   t.status AS status,
                   t.startDate AS startDate,
                   t.endDate AS endDate,
                   t.finalPrice AS finalPrice,
                   t.currency AS currency,
                   t.durationDays AS durationDays,
                   cities,
                   countries,
                   activities,
                   transportTypes,
                   averageRating,
                   ratingCount,
                   participants
            """;

    private final Driver driver;

    public void upsertTravel(TravelUpsertedEvent event) {
        upsertTravel(event, null);
    }

    public void upsertTravel(TravelUpsertedEvent event, LocalDate today) {
        UUID travelId = event.travelId();
        if (travelId == null) {
            throw new IllegalArgumentException("Travel upsert event requires travelId");
        }
        Instant occurredAt = requireOccurredAt(event.occurredAt(), "TRAVEL_UPSERTED");
        String id = travelId.toString();

        List<Map<String, Object>> destinations = safeDestinations(event).stream()
                .map(destination -> {
                    Map<String, Object> map = new LinkedHashMap<>();
                    map.put("city", destination.city());
                    map.put("country", destination.country());
                    map.put("position", destination.position());
                    return map;
                })
                .toList();

        List<Map<String, Object>> activities = new ArrayList<>();
        for (TravelUpsertedEvent.DestinationData destination : safeDestinations(event)) {
            if (destination.activities() == null) {
                continue;
            }
            for (TravelUpsertedEvent.ActivityData activity : destination.activities()) {
                Map<String, Object> map = new LinkedHashMap<>();
                map.put("city", destination.city());
                map.put("country", destination.country());
                map.put("name", activity.name());
                map.put("price", activity.price() == null ? 0.0 : activity.price().doubleValue());
                map.put("optional", activity.optional());
                activities.add(map);
            }
        }

        List<String> transportTypes = event.transportTypes() == null
                ? List.of()
                : event.transportTypes();

        try (var session = driver.session()) {
            session.executeWrite(tx -> {
                if (!markProcessed(tx, event.eventId(), occurredAt)) {
                    return null;
                }
                Map<String, Object> travelParams = new LinkedHashMap<>();
                travelParams.put("id", id);
                travelParams.put("title", event.title() == null ? "" : event.title());
                travelParams.put("status", event.status() == null ? "DRAFT" : event.status());
                travelParams.put("startDate",
                        event.startDate() == null ? null : event.startDate().toString());
                travelParams.put("endDate",
                        event.endDate() == null ? null : event.endDate().toString());
                travelParams.put("finalPrice",
                        event.finalPrice() == null ? null : event.finalPrice().doubleValue());
                travelParams.put("currency", event.currency());
                travelParams.put("durationDays", event.durationDays());
                tx.run(UPSERT_TRAVEL, travelParams).consume();

                tx.run(DELETE_TRAVEL_RELATIONSHIPS, Map.of("id", id)).consume();
                tx.run(UPSERT_DESTINATIONS, Map.of(
                        "id", id,
                        "destinations", destinations
                )).consume();
                tx.run(UPSERT_ACTIVITIES, Map.of(
                        "id", id,
                        "activities", activities
                )).consume();
                tx.run(UPSERT_TRANSPORT_TYPES, Map.of(
                        "id", id,
                        "transportTypes", transportTypes
                )).consume();

                if (today != null) {
                    tx.run(CONVERT_CONFIRMED_SUBSCRIPTIONS_FOR_TRAVEL, Map.of(
                            "travelId", id,
                            "today", today.toString(),
                            "participatedAt", occurredAt.toString()
                    )).consume();
                }
                return null;
            });
        }
    }

    public void deleteTravel(UUID travelId) {
        deleteTravel(null, travelId, null);
    }

    public void deleteTravel(UUID eventId, UUID travelId, Instant occurredAt) {
        if (travelId == null) {
            throw new IllegalArgumentException("Travel id is required for delete");
        }
        String id = travelId.toString();
        try (var session = driver.session()) {
            session.executeWrite(tx -> {
                if (eventId != null && !markProcessed(tx, eventId, occurredAt)) {
                    return null;
                }
                tx.run(DELETE_TRAVEL, Map.of("id", id)).consume();
                return null;
            });
        }
    }

    public void handleSubscriptionCreated(
            UUID eventId,
            UUID subscriptionId,
            UUID travelId,
            String travelerId,
            Instant occurredAt) {
        requireEnvelope(eventId, occurredAt, "SUBSCRIPTION_CREATED");
        requireValue(subscriptionId, "subscriptionId");
        requireValue(travelId, "travelId");
        requireText(travelerId, "travelerId");

        try (var session = driver.session()) {
            session.executeWrite(tx -> {
                if (!markProcessed(tx, eventId, occurredAt)) {
                    return null;
                }
                SubscriptionState state = readSubscriptionState(tx, subscriptionId);
                if (state != null && !"PENDING_PAYMENT".equals(state.status())) {
                    return null;
                }
                if (isStale(state, occurredAt, 1)) {
                    return null;
                }
                tx.run(UPSERT_PENDING_SUBSCRIPTION, Map.of(
                        "travelerId", travelerId,
                        "travelId", travelId.toString(),
                        "subscriptionId", subscriptionId.toString(),
                        "occurredAt", occurredAt.toString(),
                        "eventId", eventId.toString()
                )).consume();
                writeSubscriptionState(tx, subscriptionId, "PENDING_PAYMENT", occurredAt, eventId);
                return null;
            });
        }
    }

    public void handleSubscriptionConfirmed(
            UUID eventId,
            UUID subscriptionId,
            UUID travelId,
            String travelerId,
            Instant occurredAt,
            LocalDate today) {
        requireEnvelope(eventId, occurredAt, "SUBSCRIPTION_CONFIRMED");
        requireValue(subscriptionId, "subscriptionId");
        requireValue(travelId, "travelId");
        requireText(travelerId, "travelerId");

        String subscription = subscriptionId.toString();
        String travel = travelId.toString();
        String occurred = occurredAt.toString();

        try (var session = driver.session()) {
            session.executeWrite(tx -> {
                if (!markProcessed(tx, eventId, occurredAt)) {
                    return null;
                }
                SubscriptionState state = readSubscriptionState(tx, subscriptionId);
                if (state != null && isTerminalOrCompleted(state.status())) {
                    return null;
                }
                if (isStale(state, occurredAt, 2)) {
                    return null;
                }
                tx.run(UPSERT_CONFIRMED_SUBSCRIPTION, Map.of(
                        "travelerId", travelerId,
                        "travelId", travel,
                        "subscriptionId", subscription,
                        "occurredAt", occurred,
                        "eventId", eventId.toString()
                )).consume();

                boolean converted = false;
                if (today != null) {
                    Record conversion = tx.run(CONVERT_SINGLE_SUBSCRIPTION, Map.of(
                            "travelerId", travelerId,
                            "travelId", travel,
                            "subscriptionId", subscription,
                            "today", today.toString(),
                            "occurredAt", occurred
                    )).single();
                    converted = conversion != null
                            && !conversion.get("converted").isNull()
                            && conversion.get("converted").asLong() > 0;
                }
                writeSubscriptionState(tx, subscriptionId,
                        converted ? "COMPLETED" : "CONFIRMED", occurredAt, eventId);
                return null;
            });
        }
    }

    public void handleSubscriptionCancelled(
            UUID eventId,
            UUID subscriptionId,
            UUID travelId,
            String travelerId,
            Instant occurredAt) {
        handleSubscriptionRemoval(
                eventId, subscriptionId, travelId, travelerId, occurredAt,
                "SUBSCRIPTION_CANCELLED", "CANCELLED", 3, false);
    }

    public void handleSubscriptionExpired(
            UUID eventId,
            UUID subscriptionId,
            UUID travelId,
            String travelerId,
            Instant occurredAt) {
        handleSubscriptionRemoval(
                eventId, subscriptionId, travelId, travelerId, occurredAt,
                "SUBSCRIPTION_EXPIRED", "EXPIRED", 3, true);
    }

    private void handleSubscriptionRemoval(
            UUID eventId,
            UUID subscriptionId,
            UUID travelId,
            String travelerId,
            Instant occurredAt,
            String eventType,
            String targetStatus,
            int rank,
            boolean onlyPending) {
        requireEnvelope(eventId, occurredAt, eventType);
        requireValue(subscriptionId, "subscriptionId");
        requireValue(travelId, "travelId");
        requireText(travelerId, "travelerId");

        String subscription = subscriptionId.toString();
        String travel = travelId.toString();

        try (var session = driver.session()) {
            session.executeWrite(tx -> {
                if (!markProcessed(tx, eventId, occurredAt)) {
                    return null;
                }
                SubscriptionState state = readSubscriptionState(tx, subscriptionId);
                if (isStale(state, occurredAt, rank)) {
                    return null;
                }
                if (onlyPending && state != null
                        && !"PENDING_PAYMENT".equals(state.status())
                        && !"EXPIRED".equals(state.status())) {
                    return null;
                }
                tx.run(DELETE_SUBSCRIPTION_RELATIONSHIP, Map.of(
                        "travelerId", travelerId,
                        "travelId", travel,
                        "subscriptionId", subscription
                )).consume();
                tx.run(DELETE_PARTICIPATION_RELATIONSHIP, Map.of(
                        "travelerId", travelerId,
                        "travelId", travel,
                        "subscriptionId", subscription
                )).consume();
                writeSubscriptionState(tx, subscriptionId, targetStatus, occurredAt, eventId);
                return null;
            });
        }
    }

    public void reconcileCompletedSubscriptions(LocalDate today, Instant reconciledAt) {
        if (today == null) {
            return;
        }
        Instant at = reconciledAt == null ? Instant.now() : reconciledAt;
        try (var session = driver.session()) {
            session.executeWrite(tx -> {
                tx.run(RECONCILE_COMPLETED_SUBSCRIPTIONS, Map.of(
                        "today", today.toString(),
                        "participatedAt", at.toString()
                )).consume();
                return null;
            });
        }
    }

    public void rateTravel(
            UUID eventId,
            UUID feedbackId,
            UUID travelId,
            String travelerId,
            int rating,
            Instant occurredAt) {
        requireEnvelope(eventId, occurredAt, "FEEDBACK_CREATED");
        requireValue(feedbackId, "feedbackId");
        requireValue(travelId, "travelId");
        requireText(travelerId, "travelerId");
        if (rating < 1 || rating > 5) {
            throw new IllegalArgumentException("Feedback rating must be between 1 and 5");
        }
        try (var session = driver.session()) {
            session.executeWrite(tx -> {
                if (!markProcessed(tx, eventId, occurredAt)) {
                    return null;
                }
                tx.run(RATE_TRAVEL, Map.of(
                        "travelerId", travelerId,
                        "travelId", travelId.toString(),
                        "rating", rating,
                        "ratedAt", occurredAt.toString(),
                        "feedbackId", feedbackId.toString()
                )).consume();
                return null;
            });
        }
    }

    public void unrateTravel(
            UUID eventId,
            UUID feedbackId,
            UUID travelId,
            String travelerId,
            Instant occurredAt) {
        requireEnvelope(eventId, occurredAt, "FEEDBACK_DELETED");
        requireValue(feedbackId, "feedbackId");
        requireValue(travelId, "travelId");
        requireText(travelerId, "travelerId");
        try (var session = driver.session()) {
            session.executeWrite(tx -> {
                if (!markProcessed(tx, eventId, occurredAt)) {
                    return null;
                }
                tx.run(UNRATE_TRAVEL, Map.of(
                        "travelerId", travelerId,
                        "travelId", travelId.toString(),
                        "feedbackId", feedbackId.toString()
                )).consume();
                return null;
            });
        }
    }

    public List<PopularDestinationResponse> findPopularDestinations() {
        try (var session = driver.session()) {
            return session.run(POPULAR_DESTINATIONS)
                    .list(TravelGraphRepository::toPopularDestination);
        }
    }

    private static PopularDestinationResponse toPopularDestination(Record record) {
        return new PopularDestinationResponse(record.get("name").asString(), record.get("total").asLong());
    }

    public List<TravelAttributes> findCandidates(LocalDate today, int limit) {
        try (var session = driver.session()) {
            return session.run(FIND_CANDIDATES, Map.of(
                            "today", today.toString(),
                            "limit", limit
                    ))
                    .list(TravelGraphRepository::toTravelAttributes);
        }
    }

    public List<TravelAttributes> findByIds(Collection<UUID> travelIds) {
        if (travelIds == null || travelIds.isEmpty()) {
            return List.of();
        }

        List<String> ids = travelIds.stream().map(UUID::toString).toList();
        try (var session = driver.session()) {
            return session.run(FIND_BY_IDS, Map.of("ids", ids))
                    .list(TravelGraphRepository::toTravelAttributes);
        }
    }

    private static boolean markProcessed(TransactionContext tx, UUID eventId, Instant occurredAt) {
        if (eventId == null) {
            throw new IllegalArgumentException("Event id is required for idempotent consumption");
        }
        Instant at = occurredAt == null ? Instant.now() : occurredAt;
        Record record = tx.run(MARK_PROCESSED, Map.of(
                "eventId", eventId.toString(),
                "processedAt", at.toString()
        )).single();
        return record != null
                && !record.get("created").isNull()
                && record.get("created").asBoolean();
    }

    private static SubscriptionState readSubscriptionState(
            TransactionContext tx, UUID subscriptionId) {
        Record record = tx.run(READ_SUBSCRIPTION_STATE, Map.of(
                "subscriptionId", subscriptionId.toString()
        )).single();
        if (record == null || record.get("status").isNull()) {
            return null;
        }
        String status = record.get("status").asString();
        Instant lastEventAt = null;
        Value last = record.get("lastEventAt");
        if (last != null && !last.isNull()) {
            try {
                lastEventAt = Instant.parse(last.asString());
            } catch (RuntimeException ignored) {
                lastEventAt = null;
            }
        }
        return new SubscriptionState(status, lastEventAt);
    }

    private static void writeSubscriptionState(
            TransactionContext tx,
            UUID subscriptionId,
            String status,
            Instant occurredAt,
            UUID eventId) {
        tx.run(UPSERT_SUBSCRIPTION_STATE, Map.of(
                "subscriptionId", subscriptionId.toString(),
                "status", status,
                "occurredAt", occurredAt.toString(),
                "eventId", eventId.toString()
        )).consume();
    }

    private static boolean isStale(
            SubscriptionState state, Instant occurredAt, int incomingRank) {
        if (state == null || state.lastEventAt() == null) {
            return false;
        }
        if (occurredAt.isBefore(state.lastEventAt())) {
            return true;
        }
        return occurredAt.equals(state.lastEventAt())
                && statusRank(state.status()) > incomingRank;
    }

    private static int statusRank(String status) {
        if (status == null) {
            return 0;
        }
        return switch (status) {
            case "PENDING_PAYMENT" -> 1;
            case "CONFIRMED" -> 2;
            case "CANCELLED", "EXPIRED" -> 3;
            case "COMPLETED" -> 4;
            default -> 0;
        };
    }

    private static boolean isTerminalOrCompleted(String status) {
        return "CANCELLED".equals(status)
                || "EXPIRED".equals(status)
                || "COMPLETED".equals(status);
    }

    private static List<TravelUpsertedEvent.DestinationData> safeDestinations(
            TravelUpsertedEvent event) {
        return event.destinations() == null ? List.of() : event.destinations();
    }

    private static Instant requireOccurredAt(Instant occurredAt, String eventType) {
        if (occurredAt == null) {
            throw new IllegalArgumentException(eventType + " event requires occurredAt");
        }
        return occurredAt;
    }

    private static void requireEnvelope(UUID eventId, Instant occurredAt, String eventType) {
        if (eventId == null) {
            throw new IllegalArgumentException(eventType + " event requires eventId");
        }
        requireOccurredAt(occurredAt, eventType);
    }

    private static void requireValue(Object value, String field) {
        if (value == null) {
            throw new IllegalArgumentException(field + " is required");
        }
    }

    private static void requireText(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + " is required");
        }
    }

    private static TravelAttributes toTravelAttributes(Record record) {
        return new TravelAttributes(
                uuid(record.get("id")),
                text(record.get("title")),
                text(record.get("status")),
                date(record.get("startDate")),
                date(record.get("endDate")),
                decimal(record.get("finalPrice")),
                text(record.get("currency")),
                record.get("durationDays").isNull() ? 0L : record.get("durationDays").asLong(),
                strings(record.get("cities")),
                strings(record.get("countries")),
                strings(record.get("activities")),
                strings(record.get("transportTypes")),
                record.get("averageRating").isNull() ? 0.0 : record.get("averageRating").asDouble(),
                record.get("ratingCount").isNull() ? 0 : record.get("ratingCount").asInt(),
                record.get("participants").isNull() ? 0 : record.get("participants").asInt()
        );
    }

    private static UUID uuid(Value value) {
        return value == null || value.isNull() ? null : UUID.fromString(value.asString());
    }

    private static String text(Value value) {
        return value == null || value.isNull() ? null : value.asString();
    }

    private static LocalDate date(Value value) {
        if (value == null || value.isNull()) {
            return null;
        }
        try {
            return LocalDate.parse(value.asString());
        } catch (DateTimeParseException exception) {
            return null;
        }
    }

    private static BigDecimal decimal(Value value) {
        return value == null || value.isNull()
                ? null
                : BigDecimal.valueOf(value.asDouble());
    }

    private static List<String> strings(Value value) {
        if (value == null || value.isNull()) {
            return List.of();
        }
        return value.asList(entry -> entry.isNull() ? null : entry.asString()).stream()
                .filter(entry -> entry != null && !entry.isBlank())
                .distinct()
                .toList();
    }

    private record SubscriptionState(String status, Instant lastEventAt) {}
}
