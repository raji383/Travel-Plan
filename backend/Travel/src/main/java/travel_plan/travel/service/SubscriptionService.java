package travel_plan.travel.service;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;

import lombok.RequiredArgsConstructor;
import org.springframework.transaction.annotation.Transactional;
import travel_plan.travel.dto.events.SubscriptionCancelledEvent;
import travel_plan.travel.dto.events.SubscriptionConfirmedEvent;
import travel_plan.travel.dto.events.SubscriptionCreatedEvent;
import travel_plan.travel.dto.events.SubscriptionExpiredEvent;
import travel_plan.travel.dto.response.AvailabilityResponse;
import travel_plan.travel.dto.response.SubscriptionPaymentInfo;
import travel_plan.travel.dto.response.SubscriptionResponse;
import travel_plan.travel.dto.response.TravelerStatsResponse;
import travel_plan.travel.dto.response.TravelerProfileResponse;
import travel_plan.travel.dto.response.TravelerParticipationResponse;
import travel_plan.travel.exceptions.ApiException;
import travel_plan.travel.model.Subscription;
import travel_plan.travel.model.Travel;
import travel_plan.travel.model.enums.SubscriptionStatus;
import travel_plan.travel.model.enums.TravelStatus;
import travel_plan.travel.repository.SubscriptionRepository;
import travel_plan.travel.repository.TravelRepository;
import travel_plan.travel.service.client.UserServiceFeignClient;
import travel_plan.travel.service.client.UserSummaryResponse;
import travel_plan.travel.model.OutboxEvent;

@Service
@RequiredArgsConstructor
public class SubscriptionService {

    private static final int MAX_ACTIVE_PAYMENT_HOLDS_PER_TRAVELER = 3;
    private static final long RESUBSCRIBE_COOLDOWN_MINUTES = 45;

    private static final List<SubscriptionStatus> ACTIVE = List.of(SubscriptionStatus.PENDING_PAYMENT,
            SubscriptionStatus.CONFIRMED);

    private final TravelRepository travelRepository;
    private final SubscriptionRepository subscriptionRepository;
    private final TravelEventOutboxService travelEventOutboxService;
    private final SubscriptionPaymentReleaseOutboxService paymentReleaseOutboxService;
    private final UserServiceFeignClient userServiceClient;
    private final Clock clock;

    @Transactional(readOnly = true)
    public long countDistinctTravelersServed(String managerId, LocalDate today) {
        return subscriptionRepository.countDistinctTravelersServed(
                managerId, TravelStatus.DRAFT, TravelStatus.CANCELLED, today, SubscriptionStatus.CONFIRMED);
    }

    @Transactional
    public SubscriptionResponse subscribe(UUID travelId, String travelerId) {
        return subscribe(travelId, travelerId, false);
    }

    @Transactional
    public SubscriptionResponse subscribe(UUID travelId, String travelerId, boolean travelManager) {
        // row lock: two travelers cannot take the last seat at the same time
        Travel travel = travelRepository.findByIdForUpdate(travelId)
                .orElseThrow(() -> ApiException.notFound("Travel not found"));
        if (travelManager && travelerId.equals(travel.getCreatedBy())) {
            throw ApiException.forbidden("You cannot subscribe to your own travel");
        }
        Instant now = clock.instant();

        travel.assertSubscribable(LocalDate.now(clock));

        subscriptionRepository
                .findByTravel_IdAndTravelerIdAndStatus(travelId, travelerId, SubscriptionStatus.PENDING_PAYMENT)
                .filter(s -> s.getExpiresAt() != null && s.getExpiresAt().isBefore(now))
                .ifPresent(s -> {
                    s.expire();
                    subscriptionRepository.saveAndFlush(s);
                    enqueueExpired(s, now);
                });

        if (subscriptionRepository.existsActive(travelId, travelerId, ACTIVE)) {
            throw ApiException.conflict("You already have an active subscription to this travel");
        }

        Instant cooldownSince = now.minusSeconds(RESUBSCRIBE_COOLDOWN_MINUTES * 60);
        if (subscriptionRepository.existsRecentUnpaidEnd(travelId, travelerId,
                SubscriptionStatus.EXPIRED, SubscriptionStatus.CANCELLED, cooldownSince)) {
            throw ApiException.tooManyRequests(
                    "This travel is temporarily unavailable after an unpaid hold. Try again in 45 minutes.");
        }

        if (subscriptionRepository.countActivePaymentHolds(
                travelerId, SubscriptionStatus.PENDING_PAYMENT, now) >= MAX_ACTIVE_PAYMENT_HOLDS_PER_TRAVELER) {
            throw ApiException.tooManyRequests("You can have at most 3 unpaid travel holds at a time.");
        }

        long taken = subscriptionRepository.countTakenSeats(
                travelId, SubscriptionStatus.CONFIRMED, SubscriptionStatus.PENDING_PAYMENT, now);
        if (taken >= travel.getCapacity()) {
            throw ApiException.conflict("This travel is full");
        }

        Subscription saved = subscriptionRepository.save(Subscription.create(travel, travelerId, now));
        travelEventOutboxService.enqueueSubscriptionEvent(
                saved.getId(),
                OutboxEvent.EVENT_TYPE_SUBSCRIPTION_CREATED,
                new SubscriptionCreatedEvent(
                        UUID.randomUUID(),
                        OutboxEvent.EVENT_TYPE_SUBSCRIPTION_CREATED,
                        now,
                        saved.getId(),
                        saved.getTravel().getId(),
                        saved.getTravelerId(),
                        saved.getStatus().name(),
                        saved.getAmount(),
                        saved.getCurrency()));
        return SubscriptionResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public List<SubscriptionResponse> listMine(String travelerId) {
        return subscriptionRepository.findByTravelerIdOrderByCreatedAtDesc(travelerId)
                .stream().map(SubscriptionResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public TravelerStatsResponse statsMine(String travelerId) {
        return new TravelerStatsResponse(
                subscriptionRepository.countByTravelerIdAndStatusAndTravel_EndDateBeforeAndTravel_StatusNot(
                        travelerId, SubscriptionStatus.CONFIRMED, LocalDate.now(clock), TravelStatus.CANCELLED),
                subscriptionRepository.countByTravelerIdAndStatusAndCancelledBy(
                        travelerId, SubscriptionStatus.CANCELLED, travelerId));
    }

    @Transactional(readOnly = true)
    public SubscriptionResponse get(UUID id, String userId, boolean admin) {
        Subscription s = load(id);
        assertCanAccess(s, userId, admin);
        return SubscriptionResponse.from(s);
    }

    @Transactional
    public SubscriptionResponse cancel(UUID id, String userId, boolean admin) {
        Subscription s = load(id);
        boolean owner = s.isOwnedBy(userId);
        boolean manager = isManagerOf(s, userId);
        if (!owner && !manager && !admin) {
            throw ApiException.forbidden("Not allowed");
        }

        boolean wasConfirmed = s.getStatus() == SubscriptionStatus.CONFIRMED;
        boolean enforceCutoff = owner && !manager && !admin;
        Instant now = clock.instant();
        s.cancel(userId, LocalDate.now(clock), now, enforceCutoff);
        paymentReleaseOutboxService.enqueue(s.getId(),
                wasConfirmed ? "SUBSCRIPTION_CANCELLED" : "UNPAID_CANCELLED", now);

        travelEventOutboxService.enqueueSubscriptionEvent(
                s.getId(),
                OutboxEvent.EVENT_TYPE_SUBSCRIPTION_CANCELLED,
                new SubscriptionCancelledEvent(
                        UUID.randomUUID(),
                        OutboxEvent.EVENT_TYPE_SUBSCRIPTION_CANCELLED,
                        now,
                        s.getId(), s.getTravel().getId(), s.getTravelerId(), s.getPaymentId(), wasConfirmed));
        return SubscriptionResponse.from(s);
    }

    @Transactional(readOnly = true)
    public List<SubscriptionResponse> listForTravel(UUID travelId, String userId, boolean admin) {
        Travel travel = travelRepository.findById(travelId)
                .orElseThrow(() -> ApiException.notFound("Travel not found"));
        if (!admin && !userId.equals(travel.getCreatedBy())) {
            throw ApiException.forbidden("Not your travel");
        }
        return subscriptionRepository.findByTravel_IdOrderByCreatedAtDesc(travelId)
                .stream().map(subscription -> {
                    SubscriptionResponse response = SubscriptionResponse.from(subscription);
                    UserSummaryResponse traveler = getTravelerSummary(subscription.getTravelerId());
                    return traveler == null ? response : response.withTraveler(traveler.username(), traveler.email());
                }).toList();
    }

    @Transactional(readOnly = true)
    public TravelerProfileResponse travelerProfile(UUID travelId, String travelerId, String userId, boolean admin) {
        Travel travel = travelRepository.findById(travelId)
                .orElseThrow(() -> ApiException.notFound("Travel not found"));
        if (!admin && !userId.equals(travel.getCreatedBy())) {
            throw ApiException.forbidden("Not your travel");
        }
        if (!subscriptionRepository.existsByTravel_IdAndTravelerId(travelId, travelerId)) {
            throw ApiException.notFound("Traveler subscription not found");
        }
        UserSummaryResponse profile = getTravelerSummary(travelerId);
        if (profile == null) {
            throw ApiException.notFound("Traveler profile not found");
        }
        List<TravelerParticipationResponse> history = subscriptionRepository
                .findByTravel_CreatedByAndTravelerIdOrderByCreatedAtDesc(travel.getCreatedBy(), travelerId)
                .stream().map(TravelerParticipationResponse::from).toList();
        return new TravelerProfileResponse(profile.username(), profile.lastName(), history);
    }

    private UserSummaryResponse getTravelerSummary(String travelerId) {
        try {
            return userServiceClient.getUserSummary(UUID.fromString(travelerId));
        } catch (RuntimeException ex) {
            return null;
        }
    }

    @Transactional(readOnly = true)
    public AvailabilityResponse availability(UUID travelId) {
        Travel travel = travelRepository.findById(travelId)
                .orElseThrow(() -> ApiException.notFound("Travel not found"));
        long taken = subscriptionRepository.countTakenSeats(
                travelId, SubscriptionStatus.CONFIRMED, SubscriptionStatus.PENDING_PAYMENT, clock.instant());
        return new AvailabilityResponse(travelId, travel.getCapacity(), taken,
                Math.max(0, travel.getCapacity() - taken));
    }

    @Transactional(readOnly = true)
    public SubscriptionPaymentInfo paymentInfo(UUID subscriptionId) {
        Subscription subscription = load(subscriptionId);
        return new SubscriptionPaymentInfo(subscription.getId(), subscription.getTravel().getId(),
                subscription.getTravelerId(), subscription.getStatus().name(), subscription.getAmount(),
                subscription.getCurrency(), subscription.getExpiresAt(),
                subscription.getTravel().getCreatedBy(), subscription.getTravel().getEndDate());

    }

    @Transactional
    public boolean confirmPayment(UUID subscriptionId, String paymentId) {
        Subscription s = load(subscriptionId);
        if (s.getStatus() == SubscriptionStatus.CONFIRMED && paymentId.equals(s.getPaymentId())) {
            return true;
        }
        Instant now = clock.instant();
        boolean expiredPending = s.getStatus() == SubscriptionStatus.PENDING_PAYMENT
                && s.getExpiresAt() != null
                && !s.getExpiresAt().isAfter(now);
        if (s.getStatus() != SubscriptionStatus.PENDING_PAYMENT || expiredPending) {
            if (expiredPending) {
                s.expire();
                subscriptionRepository.saveAndFlush(s);
            }
            travelEventOutboxService.enqueueSubscriptionEvent(
                    s.getId(),
                    OutboxEvent.EVENT_TYPE_SUBSCRIPTION_CANCELLED,
                    new SubscriptionCancelledEvent(
                            UUID.randomUUID(),
                            OutboxEvent.EVENT_TYPE_SUBSCRIPTION_CANCELLED,
                            now,
                            s.getId(), s.getTravel().getId(), s.getTravelerId(), paymentId, true));
            return false;
        }
        s.confirm(paymentId, now);
        travelEventOutboxService.enqueueSubscriptionEvent(
                s.getId(),
                OutboxEvent.EVENT_TYPE_SUBSCRIPTION_CONFIRMED,
                new SubscriptionConfirmedEvent(
                        UUID.randomUUID(),
                        OutboxEvent.EVENT_TYPE_SUBSCRIPTION_CONFIRMED,
                        now,
                        s.getId(), s.getTravel().getId(), s.getTravelerId()));
        return true;
    }

    @Transactional
    public int expirePending() {
        Instant now = clock.instant();
        List<Subscription> stale = subscriptionRepository.findByStatusAndExpiresAtBefore(
                SubscriptionStatus.PENDING_PAYMENT, now);
        for (Subscription s : stale) {
            s.expire();
            subscriptionRepository.saveAndFlush(s);
            enqueueExpired(s, now);
        }
        return stale.size();
    }

    @Transactional
    public int cancelAllForTravel(UUID travelId, String cancelledBy) {
        List<Subscription> active = subscriptionRepository.findByTravel_IdAndStatusIn(travelId, ACTIVE);
        Instant now = clock.instant();
        LocalDate today = LocalDate.now(clock);
        for (Subscription subscription : active) {
            boolean wasConfirmed = subscription.getStatus() == SubscriptionStatus.CONFIRMED;
            subscription.cancel(cancelledBy, today, now, false);
            paymentReleaseOutboxService.enqueue(subscription.getId(),
                    wasConfirmed ? "SUBSCRIPTION_CANCELLED" : "UNPAID_CANCELLED", now);
            travelEventOutboxService.enqueueSubscriptionEvent(
                    subscription.getId(),
                    OutboxEvent.EVENT_TYPE_SUBSCRIPTION_CANCELLED,
                    new SubscriptionCancelledEvent(
                            UUID.randomUUID(),
                            OutboxEvent.EVENT_TYPE_SUBSCRIPTION_CANCELLED,
                            now,
                            subscription.getId(), travelId, subscription.getTravelerId(),
                            subscription.getPaymentId(), wasConfirmed));
        }
        return active.size();
    }

    private void enqueueExpired(Subscription subscription, Instant occurredAt) {
        paymentReleaseOutboxService.enqueue(subscription.getId(), "UNPAID_CANCELLED", occurredAt);
        travelEventOutboxService.enqueueSubscriptionEvent(
                subscription.getId(),
                OutboxEvent.EVENT_TYPE_SUBSCRIPTION_EXPIRED,
                new SubscriptionExpiredEvent(
                        UUID.randomUUID(),
                        OutboxEvent.EVENT_TYPE_SUBSCRIPTION_EXPIRED,
                        occurredAt,
                        subscription.getId(),
                        subscription.getTravel().getId(),
                        subscription.getTravelerId(),
                        subscription.getStatus().name()));
    }

    private Subscription load(UUID id) {
        return subscriptionRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("Subscription not found"));
    }

    private boolean isManagerOf(Subscription s, String userId) {
        return userId.equals(s.getTravel().getCreatedBy());
    }

    private void assertCanAccess(Subscription s, String userId, boolean admin) {
        if (!admin && !s.isOwnedBy(userId) && !isManagerOf(s, userId)) {
            throw ApiException.forbidden("Not allowed");
        }
    }
}
