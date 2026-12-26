package travel_plan.recommendation.service;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import lombok.extern.slf4j.Slf4j;
import travel_plan.recommendation.dto.TravelAttributes;
import travel_plan.recommendation.dto.events.TravelDeletedEvent;
import travel_plan.recommendation.dto.events.TravelUpsertedEvent;
import travel_plan.recommendation.dto.response.PopularDestinationResponse;
import travel_plan.recommendation.repository.TravelGraphRepository;

@Service
@Slf4j
public class TravelGraphService {

    private final TravelGraphRepository travelGraphRepository;
    private final Clock clock;

    @Autowired
    public TravelGraphService(TravelGraphRepository travelGraphRepository, Clock clock) {
        this.travelGraphRepository = travelGraphRepository;
        this.clock = clock;
    }

    public TravelGraphService(TravelGraphRepository travelGraphRepository) {
        this(travelGraphRepository, Clock.systemUTC());
    }

    public void upsertTravel(TravelUpsertedEvent event) {
        travelGraphRepository.upsertTravel(event, LocalDate.now(clock));
    }

    public void deleteTravel(TravelDeletedEvent event) {
        travelGraphRepository.deleteTravel(event.eventId(), event.travelId(), event.occurredAt());
    }

    public List<TravelAttributes> findCandidates(LocalDate today, int limit) {
        return travelGraphRepository.findCandidates(today, limit);
    }

    public List<TravelAttributes> findByIds(Collection<UUID> ids) {
        return travelGraphRepository.findByIds(ids);
    }

    public List<PopularDestinationResponse> getPopularDestinations() {
        return travelGraphRepository.findPopularDestinations();
    }

    public void handleSubscriptionCreated(
            UUID eventId,
            UUID subscriptionId,
            UUID travelId,
            String travelerId,
            Instant occurredAt) {
        travelGraphRepository.handleSubscriptionCreated(
                eventId, subscriptionId, travelId, travelerId, occurredAt);
    }

    public void handleSubscriptionConfirmed(
            UUID eventId,
            UUID subscriptionId,
            UUID travelId,
            String travelerId,
            Instant occurredAt) {
        travelGraphRepository.handleSubscriptionConfirmed(
                eventId, subscriptionId, travelId, travelerId, occurredAt, LocalDate.now(clock));
    }

    public void handleSubscriptionCancelled(
            UUID eventId,
            UUID subscriptionId,
            UUID travelId,
            String travelerId,
            Instant occurredAt) {
        travelGraphRepository.handleSubscriptionCancelled(
                eventId, subscriptionId, travelId, travelerId, occurredAt);
    }

    public void handleSubscriptionExpired(
            UUID eventId,
            UUID subscriptionId,
            UUID travelId,
            String travelerId,
            Instant occurredAt) {
        travelGraphRepository.handleSubscriptionExpired(
                eventId, subscriptionId, travelId, travelerId, occurredAt);
    }

    public void rateTravel(
            UUID eventId,
            UUID feedbackId,
            UUID travelId,
            String travelerId,
            int rating,
            Instant occurredAt) {
        travelGraphRepository.rateTravel(
                eventId, feedbackId, travelId, travelerId, rating, occurredAt);
    }

    public void unrateTravel(
            UUID eventId,
            UUID feedbackId,
            UUID travelId,
            String travelerId,
            Instant occurredAt) {
        travelGraphRepository.unrateTravel(
                eventId, feedbackId, travelId, travelerId, occurredAt);
    }

    /**
     * Converts confirmed subscriptions for archived travels whose end date has
     * passed into completed participation relationships. Safe to invoke
     * repeatedly; the graph transaction is idempotent.
     */
    public void reconcileCompletedSubscriptions() {
        Instant now = clock.instant();
        LocalDate today = LocalDate.now(clock);
        try {
            travelGraphRepository.reconcileCompletedSubscriptions(today, now);
        } catch (RuntimeException exception) {
            log.warn("Failed to reconcile completed subscriptions; will retry next cycle", exception);
        }
    }
}
