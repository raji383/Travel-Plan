package travel_plan.recommendation.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import travel_plan.recommendation.dto.TravelAttributes;
import travel_plan.recommendation.dto.events.TravelDeletedEvent;
import travel_plan.recommendation.dto.events.TravelUpsertedEvent;
import travel_plan.recommendation.repository.TravelGraphRepository;

class TravelGraphServiceTest {

    private final TravelGraphRepository repository = mock(TravelGraphRepository.class);
    private final TravelGraphService service = new TravelGraphService(repository);

    @Test
    void delegatesUpsertAndDeleteWithEnvelopeIdentity() {
        UUID eventId = UUID.randomUUID();
        java.time.Instant occurredAt = java.time.Instant.parse("2026-06-15T12:00:00Z");
        TravelUpsertedEvent upsert = new TravelUpsertedEvent(
                eventId, "TRAVEL_UPSERTED", occurredAt, UUID.randomUUID(),
                "Trip", "PUBLISHED", null, null, null, "MAD", 3,
                List.of(), List.of());
        TravelDeletedEvent delete = new TravelDeletedEvent(
                UUID.randomUUID(), "TRAVEL_DELETED", occurredAt, UUID.randomUUID());

        service.upsertTravel(upsert);
        service.deleteTravel(delete);

        verify(repository).upsertTravel(org.mockito.ArgumentMatchers.eq(upsert), org.mockito.ArgumentMatchers.any());
        verify(repository).deleteTravel(delete.eventId(), delete.travelId(), delete.occurredAt());
    }

    @Test
    void delegatesSubscriptionAndFeedbackLifecycleOperations() {
        UUID eventId = UUID.randomUUID();
        UUID subscriptionId = UUID.randomUUID();
        UUID travelId = UUID.randomUUID();
        UUID feedbackId = UUID.randomUUID();
        java.time.Instant occurredAt = java.time.Instant.parse("2026-06-15T12:00:00Z");

        service.handleSubscriptionCreated(eventId, subscriptionId, travelId, "traveler-1", occurredAt);
        service.handleSubscriptionConfirmed(eventId, subscriptionId, travelId, "traveler-1", occurredAt);
        service.handleSubscriptionCancelled(eventId, subscriptionId, travelId, "traveler-1", occurredAt);
        service.handleSubscriptionExpired(eventId, subscriptionId, travelId, "traveler-1", occurredAt);
        service.rateTravel(eventId, feedbackId, travelId, "traveler-1", 5, occurredAt);
        service.unrateTravel(eventId, feedbackId, travelId, "traveler-1", occurredAt);

        verify(repository).handleSubscriptionCreated(
                eventId, subscriptionId, travelId, "traveler-1", occurredAt);
        verify(repository).handleSubscriptionConfirmed(
                org.mockito.ArgumentMatchers.eq(eventId), org.mockito.ArgumentMatchers.eq(subscriptionId),
                org.mockito.ArgumentMatchers.eq(travelId), org.mockito.ArgumentMatchers.eq("traveler-1"),
                org.mockito.ArgumentMatchers.eq(occurredAt), org.mockito.ArgumentMatchers.any(LocalDate.class));
        verify(repository).handleSubscriptionCancelled(
                eventId, subscriptionId, travelId, "traveler-1", occurredAt);
        verify(repository).handleSubscriptionExpired(
                eventId, subscriptionId, travelId, "traveler-1", occurredAt);
        verify(repository).rateTravel(
                eventId, feedbackId, travelId, "traveler-1", 5, occurredAt);
        verify(repository).unrateTravel(eventId, feedbackId, travelId, "traveler-1", occurredAt);
    }

    @Test
    void delegatesLookups() {
        LocalDate today = LocalDate.of(2026, 12, 26);
        UUID id = UUID.randomUUID();
        TravelAttributes attributes = new TravelAttributes(
                id, "Trip", "PUBLISHED", today, today.plusDays(3),
                null, "MAD", 4, List.of(), List.of(), List.of(), List.of(),
                0, 0, 0);
        when(repository.findCandidates(today, 20)).thenReturn(List.of(attributes));
        when(repository.findByIds(List.of(id))).thenReturn(List.of(attributes));

        assertThat(service.findCandidates(today, 20)).containsExactly(attributes);
        assertThat(service.findByIds(List.of(id))).containsExactly(attributes);
    }

    @Test
    void reconciliationSwallowsTransientFailureForNextScheduledRun() {
        org.mockito.Mockito.doThrow(new RuntimeException("neo4j down"))
                .when(repository).reconcileCompletedSubscriptions(
                        org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any());

        service.reconcileCompletedSubscriptions();

        verify(repository).reconcileCompletedSubscriptions(
                org.mockito.ArgumentMatchers.any(LocalDate.class),
                org.mockito.ArgumentMatchers.any(java.time.Instant.class));
    }
}
