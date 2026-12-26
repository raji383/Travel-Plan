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
import org.neo4j.driver.Value;
import org.springframework.stereotype.Repository;

import lombok.RequiredArgsConstructor;
import travel_plan.recommendation.dto.TravelAttributes;
import travel_plan.recommendation.dto.events.TravelUpsertedEvent;
import travel_plan.recommendation.dto.response.PopularDestinationResponse;

@Repository
@RequiredArgsConstructor
public class TravelGraphRepository {

    private static final String UPSERT_TRAVEL = """
            MERGE (t:Travel {id: $id})
            SET t.title = $title,
                t.status = $status,
                t.startDate = $startDate,
                t.endDate = $endDate,
                t.finalPrice = $finalPrice,
                t.currency = $currency,
                t.durationDays = $durationDays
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

    private static final String SUBSCRIBE_TRAVELER = """
            MERGE (tr:Traveler {id: $travelerId})
            WITH tr
            MATCH (t:Travel {id: $travelId})
            MERGE (tr)-[r:SUBSCRIBED_TO]->(t)
            SET r.subscribedAt = $subscribedAt
            """;

    private static final String UNSUBSCRIBE_TRAVELER = """
            MATCH (tr:Traveler {id: $travelerId})-[r:SUBSCRIBED_TO]->(t:Travel {id: $travelId})
            DELETE r
            """;

    private static final String PARTICIPATE_TRAVELER = """
            MERGE (tr:Traveler {id: $travelerId})
            WITH tr
            MATCH (t:Travel {id: $travelId})
            MERGE (tr)-[r:PARTICIPATED_IN]->(t)
            SET r.participatedAt = $participatedAt
            """;

    private static final String UNPARTICIPATE_TRAVELER = """
            MATCH (tr:Traveler {id: $travelerId})-[r:PARTICIPATED_IN]->(t:Travel {id: $travelId})
            DELETE r
            """;

    private static final String RATE_TRAVEL = """
            MERGE (tr:Traveler {id: $travelerId})
            WITH tr
            MATCH (t:Travel {id: $travelId})
            MERGE (tr)-[r:RATED]->(t)
            SET r.rating = $rating,
                r.ratedAt = $ratedAt
            """;

    private static final String UNRATE_TRAVEL = """
            MATCH (tr:Traveler {id: $travelerId})-[r:RATED]->(t:Travel {id: $travelId})
            DELETE r
            """;

    private static final String POPULAR_DESTINATIONS = """
            MATCH (:Travel)-[:VISITS]->(c:City)
            RETURN c.name AS name, count(*) AS total
            ORDER BY total DESC
            LIMIT 5
            """;

    private static final String CANDIDATE_RETURN = """
            RETURN t.id AS id,
                   t.title AS title,
                   t.status AS status,
                   t.startDate AS startDate,
                   t.endDate AS endDate,
                   t.finalPrice AS finalPrice,
                   t.currency AS currency,
                   t.durationDays AS durationDays,
                   collect(DISTINCT c.name) AS cities,
                   collect(DISTINCT c.country) AS countries,
                   collect(DISTINCT a.name) AS activities,
                   collect(DISTINCT tt.name) AS transportTypes,
                   coalesce(avg(r.rating), 0.0) AS averageRating,
                   count(DISTINCT r) AS ratingCount,
                   count(DISTINCT p) AS participants
            """;

    private static final String FIND_CANDIDATES = """
            MATCH (t:Travel)
            WHERE t.status = 'PUBLISHED'
              AND (t.endDate IS NULL OR t.endDate >= $today)
            OPTIONAL MATCH (t)-[:VISITS]->(c:City)
            OPTIONAL MATCH (t)-[:OFFERS]->(a:Activity)
            OPTIONAL MATCH (t)-[:USES_TRANSPORT]->(tt:TransportType)
            OPTIONAL MATCH (p:Traveler)-[:PARTICIPATED_IN]->(t)
            OPTIONAL MATCH (:Traveler)-[r:RATED]->(t)
            """ + CANDIDATE_RETURN + """
            ORDER BY participants DESC, averageRating DESC
            LIMIT $limit
            """;

    private static final String FIND_BY_IDS = """
            MATCH (t:Travel)
            WHERE t.id IN $ids
            OPTIONAL MATCH (t)-[:VISITS]->(c:City)
            OPTIONAL MATCH (t)-[:OFFERS]->(a:Activity)
            OPTIONAL MATCH (t)-[:USES_TRANSPORT]->(tt:TransportType)
            OPTIONAL MATCH (p:Traveler)-[:PARTICIPATED_IN]->(t)
            OPTIONAL MATCH (:Traveler)-[r:RATED]->(t)
            """ + CANDIDATE_RETURN;

    private final Driver driver;

    public void upsertTravel(TravelUpsertedEvent event) {
        String travelId = event.travelId().toString();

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
                Map<String, Object> travelParams = new LinkedHashMap<>();
                travelParams.put("id", travelId);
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

                tx.run(DELETE_TRAVEL_RELATIONSHIPS, Map.of("id", travelId)).consume();
                tx.run(UPSERT_DESTINATIONS, Map.of(
                        "id", travelId,
                        "destinations", destinations
                )).consume();
                tx.run(UPSERT_ACTIVITIES, Map.of(
                        "id", travelId,
                        "activities", activities
                )).consume();
                tx.run(UPSERT_TRANSPORT_TYPES, Map.of(
                        "id", travelId,
                        "transportTypes", transportTypes
                )).consume();
                return null;
            });
        }
    }

    public void deleteTravel(UUID travelId) {
        try (var session = driver.session()) {
            session.run(DELETE_TRAVEL, Map.of("id", travelId.toString())).consume();
        }
    }

    public void subscribeTraveler(String travelerId, UUID travelId, Instant subscribedAt) {
        try (var session = driver.session()) {
            session.run(SUBSCRIBE_TRAVELER, Map.of(
                    "travelerId", travelerId,
                    "travelId", travelId.toString(),
                    "subscribedAt", subscribedAt.toString())).consume();
        }
    }

    public void unsubscribeTraveler(String travelerId, UUID travelId) {
        try (var session = driver.session()) {
            session.run(UNSUBSCRIBE_TRAVELER, Map.of(
                    "travelerId", travelerId,
                    "travelId", travelId.toString())).consume();
        }
    }

    public void participateTraveler(String travelerId, UUID travelId, Instant participatedAt) {
        try (var session = driver.session()) {
            session.run(PARTICIPATE_TRAVELER, Map.of(
                    "travelerId", travelerId,
                    "travelId", travelId.toString(),
                    "participatedAt", participatedAt.toString())).consume();
        }
    }

    public void unparticipateTraveler(String travelerId, UUID travelId) {
        try (var session = driver.session()) {
            session.run(UNPARTICIPATE_TRAVELER, Map.of(
                    "travelerId", travelerId,
                    "travelId", travelId.toString())).consume();
        }
    }

    public void rateTravel(String travelerId, UUID travelId, int rating, Instant ratedAt) {
        try (var session = driver.session()) {
            session.run(RATE_TRAVEL, Map.of(
                    "travelerId", travelerId,
                    "travelId", travelId.toString(),
                    "rating", rating,
                    "ratedAt", ratedAt.toString())).consume();
        }
    }

    public void unrateTravel(String travelerId, UUID travelId) {
        try (var session = driver.session()) {
            session.run(UNRATE_TRAVEL, Map.of(
                    "travelerId", travelerId,
                    "travelId", travelId.toString())).consume();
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

    private static List<TravelUpsertedEvent.DestinationData> safeDestinations(
            TravelUpsertedEvent event) {
        return event.destinations() == null ? List.of() : event.destinations();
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
}
