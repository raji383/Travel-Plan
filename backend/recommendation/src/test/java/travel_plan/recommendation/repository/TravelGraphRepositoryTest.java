package travel_plan.recommendation.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.neo4j.driver.Driver;
import org.neo4j.driver.Record;
import org.neo4j.driver.Result;
import org.neo4j.driver.Session;
import org.neo4j.driver.TransactionCallback;
import org.neo4j.driver.TransactionContext;
import org.neo4j.driver.Value;

import travel_plan.recommendation.dto.events.TravelUpsertedEvent;

class TravelGraphRepositoryTest {

    private final Driver driver = mock(Driver.class);
    private final Session session = mock(Session.class);
    private final TransactionContext transaction = mock(TransactionContext.class);
    private final Result result = mock(Result.class);
    private final Result markResult = mock(Result.class);
    private final Record markRecord = mock(Record.class);
    private final Value createdValue = mock(Value.class);
    private final TravelGraphRepository repository = new TravelGraphRepository(driver);

    @BeforeEach
    void setUp() {
        when(driver.session()).thenReturn(session);
        when(session.run(anyString(), anyMap())).thenReturn(result);
        when(markRecord.get("created")).thenReturn(createdValue);
        when(createdValue.isNull()).thenReturn(false);
        when(createdValue.asBoolean()).thenReturn(true);
        when(markResult.single()).thenReturn(markRecord);
        when(transaction.run(anyString(), anyMap())).thenAnswer(invocation -> {
            String query = invocation.getArgument(0);
            return query.contains("ProcessedEvent") ? markResult : result;
        });
        doAnswer(invocation -> {
            TransactionCallback<?> work = invocation.getArgument(0);
            return work.execute(transaction);
        }).when(session).executeWrite(any());
    }

    @Test
    void upsertUsesIdempotentMergeQueriesAndFlattensNestedData() {
        UUID eventId = UUID.randomUUID();
        UUID travelId = UUID.randomUUID();
        Instant occurredAt = Instant.parse("2026-06-15T12:00:00Z");
        TravelUpsertedEvent event = new TravelUpsertedEvent(
                eventId, "TRAVEL_UPSERTED", occurredAt, travelId,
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
        verify(transaction, times(6)).run(queries.capture(), params.capture());

        List<String> executed = queries.getAllValues();
        assertThat(executed).allSatisfy(query -> assertThat(query).doesNotContain("CREATE ("));
        assertThat(executed.get(0)).contains("MERGE (p:ProcessedEvent {id: $eventId})");
        assertThat(executed.get(1)).contains("MERGE (t:Travel {id: $id})");
        assertThat(executed.get(1)).contains("REMOVE t.partial");
        assertThat(executed.get(2)).contains("MATCH (t:Travel {id: $id})");
        assertThat(executed.get(2)).contains("DELETE r");
        assertThat(executed.get(3)).contains("MERGE (c:City");
        assertThat(executed.get(4)).contains("MERGE (a:Activity");
        assertThat(executed.get(5)).contains("MERGE (tt:TransportType");

        Map<String, Object> markParams = params.getAllValues().get(0);
        assertThat(markParams.get("eventId")).isEqualTo(eventId.toString());
        assertThat(markParams.get("processedAt")).isEqualTo(occurredAt.toString());

        Map<String, Object> travelParams = params.getAllValues().get(1);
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
                (List<Map<String, Object>>) params.getAllValues().get(3).get("destinations");
        assertThat(destinations).singleElement().satisfies(destination -> {
            assertThat(destination.get("city")).isEqualTo("Rabat");
            assertThat(destination.get("country")).isEqualTo("Morocco");
            assertThat(destination.get("position")).isEqualTo(0);
        });

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> activities =
                (List<Map<String, Object>>) params.getAllValues().get(4).get("activities");
        assertThat(activities).singleElement().satisfies(activity -> {
            assertThat(activity.get("city")).isEqualTo("Rabat");
            assertThat(activity.get("name")).isEqualTo("Museum");
            assertThat(activity.get("price")).isEqualTo(10.0);
            assertThat(activity.get("optional")).isEqualTo(false);
        });

        assertThat(params.getAllValues().get(5).get("transportTypes"))
                .isEqualTo(List.of("FLIGHT", "BUS"));
    }

    @Test
    void duplicateEventSkipsGraphMutationAfterProcessedEventMark() {
        when(createdValue.asBoolean()).thenReturn(false);
        TravelUpsertedEvent event = new TravelUpsertedEvent(
                UUID.randomUUID(), "TRAVEL_UPSERTED", Instant.parse("2026-06-15T12:00:00Z"),
                UUID.randomUUID(),
                "Trip", "PUBLISHED", null, null, null, "MAD", 1L,
                List.of(), List.of());

        repository.upsertTravel(event);

        ArgumentCaptor<String> queries = ArgumentCaptor.forClass(String.class);
        verify(transaction, times(1)).run(queries.capture(), anyMap());
        assertThat(queries.getValue()).contains("MERGE (p:ProcessedEvent");
    }

    @Test
    void processingSameEventTwiceExecutesIdempotencyMarkAndSameQueries() {
        Instant occurredAt = Instant.parse("2026-06-15T12:00:00Z");
        TravelUpsertedEvent event = new TravelUpsertedEvent(
                UUID.randomUUID(), "TRAVEL_UPSERTED", occurredAt, UUID.randomUUID(),
                "Trip", "PUBLISHED", null, null, null, "MAD", 1L,
                List.of(), List.of());

        repository.upsertTravel(event);
        repository.upsertTravel(event);

        verify(transaction, times(12)).run(anyString(), anyMap());
        verify(transaction, times(2)).run(
                org.mockito.ArgumentMatchers.contains("MERGE (p:ProcessedEvent {id: $eventId})"),
                anyMap());
        verify(transaction, times(2)).run(
                org.mockito.ArgumentMatchers.contains("MERGE (t:Travel {id: $id})"),
                anyMap());
    }

    @Test
    void upsertRequiresOccurredAt() {
        TravelUpsertedEvent event = new TravelUpsertedEvent(
                UUID.randomUUID(), "TRAVEL_UPSERTED", null, UUID.randomUUID(),
                "Trip", "PUBLISHED", null, null, null, "MAD", 1L,
                List.of(), List.of());

        assertThatThrownBy(() -> repository.upsertTravel(event))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("occurredAt");
    }

    @Test
    void deleteUsesDetachDeleteByIdInsideWriteTransaction() {
        UUID travelId = UUID.randomUUID();

        repository.deleteTravel(travelId);

        ArgumentCaptor<String> query = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<Map<String, Object>> params = ArgumentCaptor.forClass(Map.class);
        verify(transaction).run(query.capture(), params.capture());
        assertThat(query.getValue()).contains("DETACH DELETE t");
        assertThat(params.getValue()).containsEntry("id", travelId.toString());
    }

    @Test
    void deleteWithEnvelopeRecordsProcessedEventBeforeDetachDelete() {
        UUID eventId = UUID.randomUUID();
        UUID travelId = UUID.randomUUID();
        Instant occurredAt = Instant.parse("2026-06-15T12:00:00Z");

        repository.deleteTravel(eventId, travelId, occurredAt);

        ArgumentCaptor<String> queries = ArgumentCaptor.forClass(String.class);
        verify(transaction, times(2)).run(queries.capture(), anyMap());
        assertThat(queries.getAllValues().get(0)).contains("MERGE (p:ProcessedEvent");
        assertThat(queries.getAllValues().get(1)).contains("DETACH DELETE t");
    }

    @Test
    void upsertToleratesNullNestedCollections() {
        TravelUpsertedEvent event = new TravelUpsertedEvent(
                UUID.randomUUID(), "TRAVEL_UPSERTED", Instant.parse("2026-06-15T12:00:00Z"),
                UUID.randomUUID(),
                null, null, null, null, null, null, 0L, null, null);

        repository.upsertTravel(event);

        verify(transaction, times(6)).run(anyString(), anyMap());
    }

    @Test
    void upsertWithTodayConvertsConfirmedSubscriptionsForArchivedPastTravels() {
        UUID travelId = UUID.randomUUID();
        Instant occurredAt = Instant.parse("2026-06-15T12:00:00Z");
        TravelUpsertedEvent event = new TravelUpsertedEvent(
                UUID.randomUUID(), "TRAVEL_UPSERTED", occurredAt, travelId,
                "Archived Trip", "ARCHIVED",
                LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 5),
                new BigDecimal("100.00"), "MAD", 5L, List.of(), List.of());

        repository.upsertTravel(event, LocalDate.of(2026, 6, 15));

        ArgumentCaptor<String> queries = ArgumentCaptor.forClass(String.class);
        verify(transaction, times(7)).run(queries.capture(), anyMap());
        String conversion = queries.getAllValues().get(6);
        assertThat(conversion)
                .contains("s.status = 'CONFIRMED'")
                .contains("t.status = 'ARCHIVED'")
                .contains("t.endDate < $today")
                .contains("MERGE (tr)-[p:PARTICIPATED_IN")
                .contains("DELETE s");
    }

    @Test
    void subscriptionCreatedCreatesPendingRelationshipAndTracksState() {
        UUID eventId = UUID.randomUUID();
        UUID subscriptionId = UUID.randomUUID();
        UUID travelId = UUID.randomUUID();
        Instant occurredAt = Instant.parse("2026-06-15T12:00:00Z");

        repository.handleSubscriptionCreated(
                eventId, subscriptionId, travelId, "traveler-1", occurredAt);

        ArgumentCaptor<String> queries = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<Map<String, Object>> params = ArgumentCaptor.forClass(Map.class);
        verify(transaction, times(4)).run(queries.capture(), params.capture());
        List<String> executed = queries.getAllValues();
        assertThat(executed.get(0)).contains("MERGE (p:ProcessedEvent");
        assertThat(executed.get(1)).contains("OPTIONAL MATCH (s:SubscriptionState");
        assertThat(executed.get(2))
                .contains("PENDING_PAYMENT")
                .contains("MERGE (tr)-[r:SUBSCRIBED_TO {subscriptionId: $subscriptionId}]->(t)");
        assertThat(executed.get(3))
                .contains("MERGE (s:SubscriptionState {id: $subscriptionId})");
        assertThat(params.getAllValues().get(3))
                .containsEntry("status", "PENDING_PAYMENT")
                .containsEntry("occurredAt", occurredAt.toString());
    }

    @Test
    void duplicateSubscriptionEventIsAcknowledgedWithoutGraphMutation() {
        when(createdValue.asBoolean()).thenReturn(false);

        repository.handleSubscriptionCreated(
                UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
                "traveler-1", Instant.parse("2026-06-15T12:00:00Z"));

        ArgumentCaptor<String> queries = ArgumentCaptor.forClass(String.class);
        verify(transaction, times(1)).run(queries.capture(), anyMap());
        assertThat(queries.getValue()).contains("MERGE (p:ProcessedEvent");
    }

    @Test
    void staleConfirmationIsSkippedUsingSubscriptionStateOrdering() {
        UUID subscriptionId = UUID.randomUUID();
        Instant occurredAt = Instant.parse("2026-06-15T12:00:00Z");
        Instant newer = occurredAt.plusSeconds(60);
        Result stateResult = mock(Result.class);
        Record stateRecord = mock(Record.class);
        Value statusValue = mock(Value.class);
        Value lastEventValue = mock(Value.class);
        when(stateResult.single()).thenReturn(stateRecord);
        when(stateRecord.get("status")).thenReturn(statusValue);
        when(stateRecord.get("lastEventAt")).thenReturn(lastEventValue);
        when(statusValue.isNull()).thenReturn(false);
        when(statusValue.asString()).thenReturn("CONFIRMED");
        when(lastEventValue.isNull()).thenReturn(false);
        when(lastEventValue.asString()).thenReturn(newer.toString());
        when(transaction.run(
                org.mockito.ArgumentMatchers.contains("OPTIONAL MATCH (s:SubscriptionState"),
                anyMap())).thenReturn(stateResult);

        repository.handleSubscriptionConfirmed(
                UUID.randomUUID(), subscriptionId, UUID.randomUUID(),
                "traveler-1", occurredAt, LocalDate.of(2026, 6, 15));

        ArgumentCaptor<String> queries = ArgumentCaptor.forClass(String.class);
        verify(transaction, times(2)).run(queries.capture(), anyMap());
        assertThat(queries.getAllValues().get(0)).contains("MERGE (p:ProcessedEvent");
        assertThat(queries.getAllValues().get(1)).contains("OPTIONAL MATCH (s:SubscriptionState");
    }

    @Test
    void terminalSubscriptionIgnoresLaterConfirmation() {
        Result stateResult = mock(Result.class);
        Record stateRecord = mock(Record.class);
        Value statusValue = mock(Value.class);
        Value lastEventValue = mock(Value.class);
        when(stateResult.single()).thenReturn(stateRecord);
        when(stateRecord.get("status")).thenReturn(statusValue);
        when(stateRecord.get("lastEventAt")).thenReturn(lastEventValue);
        when(statusValue.isNull()).thenReturn(false);
        when(statusValue.asString()).thenReturn("CANCELLED");
        when(lastEventValue.isNull()).thenReturn(true);
        when(transaction.run(
                org.mockito.ArgumentMatchers.contains("OPTIONAL MATCH (s:SubscriptionState"),
                anyMap())).thenReturn(stateResult);

        repository.handleSubscriptionConfirmed(
                UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
                "traveler-1", Instant.parse("2026-06-15T12:00:00Z"), LocalDate.of(2026, 6, 15));

        verify(transaction, times(2)).run(anyString(), anyMap());
    }

    @Test
    void cancellationRemovesSubscriptionAndParticipationConsistently() {
        UUID subscriptionId = UUID.randomUUID();
        Instant occurredAt = Instant.parse("2026-06-15T12:00:00Z");

        repository.handleSubscriptionCancelled(
                UUID.randomUUID(), subscriptionId, UUID.randomUUID(),
                "traveler-1", occurredAt);

        ArgumentCaptor<String> queries = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<Map<String, Object>> params = ArgumentCaptor.forClass(Map.class);
        verify(transaction, times(5)).run(queries.capture(), params.capture());
        List<String> executed = queries.getAllValues();
        assertThat(executed.get(2))
                .contains("DELETE r")
                .contains("SUBSCRIBED_TO");
        assertThat(executed.get(3))
                .contains("DELETE p")
                .contains("PARTICIPATED_IN");
        assertThat(executed.get(4)).contains("MERGE (s:SubscriptionState");
        assertThat(params.getAllValues().get(4))
                .containsEntry("status", "CANCELLED")
                .containsEntry("subscriptionId", subscriptionId.toString());
    }

    @Test
    void expirationIsIgnoredForAlreadyConfirmedSubscription() {
        Result stateResult = mock(Result.class);
        Record stateRecord = mock(Record.class);
        Value statusValue = mock(Value.class);
        Value lastEventValue = mock(Value.class);
        when(stateResult.single()).thenReturn(stateRecord);
        when(stateRecord.get("status")).thenReturn(statusValue);
        when(stateRecord.get("lastEventAt")).thenReturn(lastEventValue);
        when(statusValue.isNull()).thenReturn(false);
        when(statusValue.asString()).thenReturn("CONFIRMED");
        when(lastEventValue.isNull()).thenReturn(false);
        when(lastEventValue.asString()).thenReturn("2026-06-15T11:00:00Z");
        when(transaction.run(
                org.mockito.ArgumentMatchers.contains("OPTIONAL MATCH (s:SubscriptionState"),
                anyMap())).thenReturn(stateResult);

        repository.handleSubscriptionExpired(
                UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
                "traveler-1", Instant.parse("2026-06-15T12:00:00Z"));

        verify(transaction, times(2)).run(anyString(), anyMap());
    }

    @Test
    void feedbackRateAndUnrateUseFeedbackIdForTargetedDeletion() {
        UUID eventId = UUID.randomUUID();
        UUID feedbackId = UUID.randomUUID();
        UUID travelId = UUID.randomUUID();
        Instant occurredAt = Instant.parse("2026-06-15T12:00:00Z");

        repository.rateTravel(
                eventId, feedbackId, travelId, "traveler-1", 5, occurredAt);

        ArgumentCaptor<String> rateQueries = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<Map<String, Object>> rateParams = ArgumentCaptor.forClass(Map.class);
        verify(transaction, times(2)).run(rateQueries.capture(), rateParams.capture());
        assertThat(rateQueries.getAllValues().get(1))
                .contains("MERGE (tr)-[r:RATED]->(t)")
                .contains("r.feedbackId = $feedbackId");
        assertThat(rateParams.getAllValues().get(1))
                .containsEntry("feedbackId", feedbackId.toString())
                .containsEntry("rating", 5)
                .containsEntry("ratedAt", occurredAt.toString());

        repository.unrateTravel(
                UUID.randomUUID(), feedbackId, travelId, "traveler-1", occurredAt);

        ArgumentCaptor<String> unrateQueries = ArgumentCaptor.forClass(String.class);
        verify(transaction, times(4)).run(unrateQueries.capture(), anyMap());
        assertThat(unrateQueries.getAllValues().get(3))
                .contains("WHERE r.feedbackId = $feedbackId")
                .contains("DELETE r");
    }

    @Test
    void duplicateFeedbackEventSkipsRatingMutation() {
        when(createdValue.asBoolean()).thenReturn(false);

        repository.rateTravel(
                UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
                "traveler-1", 4, Instant.parse("2026-06-15T12:00:00Z"));

        ArgumentCaptor<String> queries = ArgumentCaptor.forClass(String.class);
        verify(transaction, times(1)).run(queries.capture(), anyMap());
        assertThat(queries.getValue()).contains("MERGE (p:ProcessedEvent");
    }

    @Test
    void candidateQueryUsesIndependentDistinctSubqueriesAndUpcomingFilters() {
        LocalDate today = LocalDate.of(2026, 6, 15);

        repository.findCandidates(today, 10);

        ArgumentCaptor<String> query = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<Map<String, Object>> params = ArgumentCaptor.forClass(Map.class);
        verify(session).run(query.capture(), params.capture());
        String cypher = query.getValue();
        assertThat(cypher)
                .contains("CALL {")
                .contains("collect(DISTINCT c.name) AS cities")
                .contains("collect(DISTINCT c.country) AS countries")
                .contains("collect(DISTINCT a.name) AS activities")
                .contains("collect(DISTINCT tt.name) AS transportTypes")
                .contains("count(DISTINCT p) AS participants")
                .contains("t.status = 'PUBLISHED'")
                .contains("t.partial IS NULL")
                .contains("t.startDate >= $today")
                .contains("t.endDate >= $today");
        assertThat(params.getValue())
                .containsEntry("today", "2026-06-15")
                .containsEntry("limit", 10);
    }

    @Test
    void reconciliationOnlyConvertsArchivedTravelsWhoseEndDateHasPassed() {
        Instant reconciledAt = Instant.parse("2026-06-15T12:00:00Z");

        repository.reconcileCompletedSubscriptions(LocalDate.of(2026, 6, 15), reconciledAt);

        ArgumentCaptor<String> query = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<Map<String, Object>> params = ArgumentCaptor.forClass(Map.class);
        verify(transaction).run(query.capture(), params.capture());
        assertThat(query.getValue())
                .contains("s.status = 'CONFIRMED'")
                .contains("t.status = 'ARCHIVED'")
                .contains("t.endDate < $today")
                .contains("MERGE (tr)-[p:PARTICIPATED_IN")
                .contains("DELETE s");
        assertThat(params.getValue())
                .containsEntry("today", "2026-06-15")
                .containsEntry("participatedAt", reconciledAt.toString());
    }
}
