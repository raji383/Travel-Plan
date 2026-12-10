package travel_plan.travel.repository;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.neo4j.driver.Driver;
import org.neo4j.driver.Record;
import org.neo4j.driver.Values;
import org.springframework.stereotype.Repository;

import lombok.RequiredArgsConstructor;
import travel_plan.travel.dto.response.PopularDestinationResponse;
import travel_plan.travel.model.Travel;

@Repository
@RequiredArgsConstructor
public class TravelGraphRepository {
    private static final String UPSERT_TRAVEL = """
            MERGE (t:Travel {id: $id})
            SET t.title = $title
            """;
    private static final String DELETE_VISITS = """
            MATCH (:Travel {id: $id})-[r:VISITS]->()
            DELETE r
            """;
    private static final String UPSERT_DESTINATIONS = """
            UNWIND $destinations AS destination
            MATCH (t:Travel {id: $id})
            MERGE (c:City {name: destination.city})
            MERGE (t)-[:VISITS {position: destination.position}]->(c)
            """;
    private static final String DELETE_TRAVEL = """
            MATCH (t:Travel {id: $id})
            DETACH DELETE t
            """;
    private static final String POPULAR_DESTINATIONS = """
            MATCH (:Travel)-[:VISITS]->(c:City)
            RETURN c.name AS name, count(*) AS total
            ORDER BY total DESC
            LIMIT 5
            """;

    private final Driver driver;

    public void syncTravel(Travel travel) {
        List<Map<String, Object>> destinations = travel.getDestinations().stream()
                .map(destination -> Map.<String, Object>of(
                        "city", destination.getCity(),
                        "position", destination.getPosition()))
                .toList();
        Map<String, Object> parameters = Map.of(
                "id", travel.getId().toString(),
                "title", travel.getTitle(),
                "destinations", destinations);

        try (var session = driver.session()) {
            session.executeWrite(tx -> {
                tx.run(UPSERT_TRAVEL, parameters).consume();
                tx.run(DELETE_VISITS, Values.parameters("id", travel.getId().toString())).consume();
                tx.run(UPSERT_DESTINATIONS, parameters).consume();
                return null;
            });
        }
    }

    public void deleteTravel(UUID travelId) {
        try (var session = driver.session()) {
            session.run(DELETE_TRAVEL, Values.parameters("id", travelId.toString())).consume();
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
}
