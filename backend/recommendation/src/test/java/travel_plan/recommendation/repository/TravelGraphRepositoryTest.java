package travel_plan.recommendation.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.neo4j.driver.Driver;
import org.neo4j.driver.Result;
import org.neo4j.driver.Session;
import org.neo4j.driver.TransactionCallback;
import org.neo4j.driver.TransactionContext;

import travel_plan.recommendation.dto.events.TravelUpsertedEvent;

class TravelGraphRepositoryTest {

    private final Driver driver = mock(Driver.class);
    private final Session session = mock(Session.class);
    private final TransactionContext transaction = mock(TransactionContext.class);
    private final Result result = mock(Result.class);
    private final TravelGraphRepository repository = new TravelGraphRepository(driver);

    @BeforeEach
    void setUp() {
        when(driver.session()).thenReturn(session);
        when(transaction.run(anyString(), anyMap())).thenReturn(result);
        when(session.run(anyString(), anyMap())).thenReturn(result);
        doAnswer(invocation -> {
            TransactionCallback<?> work = invocation.getArgument(0);
            return work.execute(transaction);
        }).when(session).executeWrite(any());
    }

    @Test
    void upsertUsesIdempotentMergeQueriesAndFlattensNestedData() {
        UUID travelId = UUID.randomUUID();
        TravelUpsertedEvent event = new TravelUpsertedEvent(
                UUID.randomUUID(), "TRAVEL_UPSERTED", null, travelId,
                "Atlas Tour", "PUBLISHED",
                LocalDate.of(2026, 2, 1), LocalDate.of(2026, 2, 5),
                new BigDecimal("90.00"), "MAD", 5L,
                List.of(new TravelUpsertedEvent.DestinationData(
                        "Rabat", "Morocco", 0,
                        List.of(new TravelUpsertedEvent.ActivityData(
                                "Museum", new BigDecimal("10.00"), false)))),
                List.of("FLIGHT", "BUS"));

        repository.upsertTravel(event);

        ArgumentCaptor<String> queries = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<Map<String, Object>> params = ArgumentCaptor.forClass(Map.class);
        verify(transaction, times(5)).run(queries.capture(), params.capture());

        List<String> executed = queries.getAllValues();
        assertThat(executed).allSatisfy(query -> assertThat(query).doesNotContain("CREATE "));
        assertThat(executed.get(0)).contains("MERGE (t:Travel {id: $id})");
        assertThat(executed.get(1)).contains("MATCH (t:Travel {id: $id})");
        assertThat(executed.get(1)).contains("DELETE r");
        assertThat(executed.get(2)).contains("MERGE (c:City");
        assertThat(executed.get(3)).contains("MERGE (a:Activity");
        assertThat(executed.get(4)).contains("MERGE (tt:TransportType");

        Map<String, Object> travelParams = params.getAllValues().get(0);
        assertThat(travelParams.get("id")).isEqualTo(travelId.toString());
        assertThat(travelParams.get("title")).isEqualTo("Atlas Tour");
        assertThat(travelParams.get("status")).isEqualTo("PUBLISHED");
        assertThat(travelParams.get("startDate")).isEqualTo("2026-02-01");
        assertThat(travelParams.get("endDate")).isEqualTo("2026-02-05");
        assertThat(travelParams.get("finalPrice")).isEqualTo(90.0);
        assertThat(travelParams.get("currency")).isEqualTo("MAD");
        assertThat(travelParams.get("durationDays")).isEqualTo(5L);

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> destinations =
                (List<Map<String, Object>>) params.getAllValues().get(2).get("destinations");
        assertThat(destinations).singleElement().satisfies(destination -> {
            assertThat(destination.get("city")).isEqualTo("Rabat");
            assertThat(destination.get("country")).isEqualTo("Morocco");
            assertThat(destination.get("position")).isEqualTo(0);
        });

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> activities =
                (List<Map<String, Object>>) params.getAllValues().get(3).get("activities");
        assertThat(activities).singleElement().satisfies(activity -> {
            assertThat(activity.get("city")).isEqualTo("Rabat");
            assertThat(activity.get("name")).isEqualTo("Museum");
            assertThat(activity.get("price")).isEqualTo(10.0);
            assertThat(activity.get("optional")).isEqualTo(false);
        });

        assertThat(params.getAllValues().get(4).get("transportTypes"))
                .isEqualTo(List.of("FLIGHT", "BUS"));
    }

    @Test
    void processingSameEventTwiceExecutesSameIdempotentMergeQueries() {
        TravelUpsertedEvent event = new TravelUpsertedEvent(
                UUID.randomUUID(), "TRAVEL_UPSERTED", null, UUID.randomUUID(),
                "Trip", "PUBLISHED", null, null, null, "MAD", 1L,
                List.of(), List.of());

        repository.upsertTravel(event);
        repository.upsertTravel(event);

        verify(transaction, times(10)).run(anyString(), anyMap());
        verify(transaction, times(2)).run(
                org.mockito.ArgumentMatchers.contains("MERGE (t:Travel {id: $id})"),
                anyMap());
    }

    @Test
    void deleteUsesDetachDeleteById() {
        UUID travelId = UUID.randomUUID();

        repository.deleteTravel(travelId);

        ArgumentCaptor<String> query = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<Map<String, Object>> params = ArgumentCaptor.forClass(Map.class);
        verify(session).run(query.capture(), params.capture());
        assertThat(query.getValue()).contains("DETACH DELETE t");
        assertThat(params.getValue()).containsEntry("id", travelId.toString());
    }

    @Test
    void upsertToleratesNullNestedCollections() {
        TravelUpsertedEvent event = new TravelUpsertedEvent(
                UUID.randomUUID(), "TRAVEL_UPSERTED", null, UUID.randomUUID(),
                null, null, null, null, null, null, 0L, null, null);

        repository.upsertTravel(event);

        verify(transaction, times(5)).run(anyString(), anyMap());
    }
}
