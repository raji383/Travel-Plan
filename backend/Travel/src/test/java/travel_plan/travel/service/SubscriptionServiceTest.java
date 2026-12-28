package travel_plan.travel.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import travel_plan.travel.model.OutboxEvent;
import travel_plan.travel.exceptions.ApiException;
import travel_plan.travel.model.Subscription;
import travel_plan.travel.model.Travel;
import travel_plan.travel.model.enums.SubscriptionStatus;
import travel_plan.travel.model.enums.TravelStatus;
import travel_plan.travel.repository.SubscriptionRepository;
import travel_plan.travel.repository.TravelRepository;
import travel_plan.travel.service.client.UserServiceFeignClient;
import travel_plan.travel.service.client.UserSummaryResponse;

@ExtendWith(MockitoExtension.class)
class SubscriptionServiceTest {

    private final Instant now = Instant.parse("2026-01-10T12:00:00Z");
    @Spy
    private Clock clock = Clock.fixed(now, ZoneOffset.UTC);

    @Mock
    private TravelRepository travelRepository;
    @Mock
    private SubscriptionRepository subscriptionRepository;
    @Mock
    private TravelEventOutboxService travelEventOutboxService;
    @Mock
    private SubscriptionPaymentReleaseOutboxService paymentReleaseOutboxService;
    @Mock
    private UserServiceFeignClient userServiceClient;

    @InjectMocks
    private SubscriptionService service;

    private Travel travel;

    @Test
    void statsMineCountsEndedConfirmedTripsAndOnlyTravelerInitiatedCancellations() {
        when(subscriptionRepository.countByTravelerIdAndStatusAndTravel_EndDateBeforeAndTravel_StatusNot(
                "traveler-1", SubscriptionStatus.CONFIRMED, LocalDate.of(2026, 1, 10), TravelStatus.CANCELLED))
                .thenReturn(4L);
        when(subscriptionRepository.countByTravelerIdAndStatusAndCancelledBy(
                "traveler-1", SubscriptionStatus.CANCELLED, "traveler-1")).thenReturn(2L);

        var stats = service.statsMine("traveler-1");

        assertThat(stats.pastTrips()).isEqualTo(4);
        assertThat(stats.cancellations()).isEqualTo(2);
    }

    @Test
    void listForTravelIncludesTravelerNameAndEmailForTheOwner() {
        UUID travelerId = UUID.randomUUID();
        Subscription subscription = Subscription.create(travel, travelerId.toString(), now);
        when(travelRepository.findById(travel.getId())).thenReturn(Optional.of(travel));
        when(subscriptionRepository.findByTravel_IdOrderByCreatedAtDesc(travel.getId())).thenReturn(List.of(subscription));
        when(userServiceClient.getUserSummary(travelerId))
                .thenReturn(new UserSummaryResponse(travelerId, "Taylor", "taylor@example.test", "Reed"));

        var result = service.listForTravel(travel.getId(), "manager-1", false);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).travelerName()).isEqualTo("Taylor");
        assertThat(result.get(0).travelerEmail()).isEqualTo("taylor@example.test");
    }

    @Test
    void travelerProfileRequiresAnExistingSubscriptionOnTheOwnedTravelAndReturnsOnlyOwnedHistory() {
        UUID travelerId = UUID.randomUUID();
        Subscription subscription = Subscription.create(travel, travelerId.toString(), now);
        when(travelRepository.findById(travel.getId())).thenReturn(Optional.of(travel));
        when(subscriptionRepository.existsByTravel_IdAndTravelerId(travel.getId(), travelerId.toString())).thenReturn(true);
        when(userServiceClient.getUserSummary(travelerId))
                .thenReturn(new UserSummaryResponse(travelerId, "Taylor", "private@example.test", "Reed"));
        when(subscriptionRepository.findByTravel_CreatedByAndTravelerIdOrderByCreatedAtDesc("manager-1", travelerId.toString()))
                .thenReturn(List.of(subscription));

        var result = service.travelerProfile(travel.getId(), travelerId.toString(), "manager-1", false);

        assertThat(result.username()).isEqualTo("Taylor");
        assertThat(result.lastName()).isEqualTo("Reed");
        assertThat(result.participationHistory()).hasSize(1);
        assertThat(result.participationHistory().get(0).travelId()).isEqualTo(travel.getId());
    }

    @Test
    void travelerProfileRejectsAnotherManagersTravelBeforeFetchingProfileData() {
        when(travelRepository.findById(travel.getId())).thenReturn(Optional.of(travel));

        assertThatThrownBy(() -> service.travelerProfile(travel.getId(), "traveler-1", "manager-2", false))
                .isInstanceOf(ApiException.class);
        verifyNoInteractions(userServiceClient);
    }

    @Test
    void statsMineReturnsZeroCountsForAUserWithNoActivity() {
        var stats = service.statsMine("new-traveler");

        assertThat(stats.pastTrips()).isZero();
        assertThat(stats.cancellations()).isZero();
        verify(subscriptionRepository).countByTravelerIdAndStatusAndTravel_EndDateBeforeAndTravel_StatusNot(
                "new-traveler", SubscriptionStatus.CONFIRMED, LocalDate.of(2026, 1, 10), TravelStatus.CANCELLED);
        verify(subscriptionRepository).countByTravelerIdAndStatusAndCancelledBy(
                "new-traveler", SubscriptionStatus.CANCELLED, "new-traveler");
    }

    @Test
    void statsMineScopesBothCountsToTheRequestedTravelerId() {
        service.statsMine("traveler-1");

        verify(subscriptionRepository).countByTravelerIdAndStatusAndTravel_EndDateBeforeAndTravel_StatusNot(
                "traveler-1", SubscriptionStatus.CONFIRMED, LocalDate.of(2026, 1, 10), TravelStatus.CANCELLED);
        verify(subscriptionRepository).countByTravelerIdAndStatusAndCancelledBy(
                "traveler-1", SubscriptionStatus.CANCELLED, "traveler-1");
    }

    @BeforeEach
    void setUp() {
        travel = new Travel();
        travel.setId(UUID.randomUUID());
        travel.setTitle("Atlas Tour");
        travel.setStatus(TravelStatus.PUBLISHED);
        travel.setStartDate(LocalDate.of(2026, 2, 1));
        travel.setEndDate(LocalDate.of(2026, 2, 5));
        travel.setBasePrice(BigDecimal.valueOf(100));
        travel.setDiscountPercent(BigDecimal.ZERO);
        travel.setCurrency("MAD");
        travel.setCapacity(2);
        travel.setCreatedBy("manager-1");
    }

    @Test
    void subscribeCreatesPendingSubscriptionWithPaymentHold() {
        when(travelRepository.findByIdForUpdate(travel.getId())).thenReturn(Optional.of(travel));
        when(subscriptionRepository.findByTravel_IdAndTravelerIdAndStatus(
                travel.getId(), "traveler-1", SubscriptionStatus.PENDING_PAYMENT))
                .thenReturn(Optional.empty());
        when(subscriptionRepository.existsActive(eq(travel.getId()), eq("traveler-1"), any()))
                .thenReturn(false);
        when(subscriptionRepository.countTakenSeats(
                travel.getId(), SubscriptionStatus.CONFIRMED, SubscriptionStatus.PENDING_PAYMENT, now))
                .thenReturn(0L);
        when(subscriptionRepository.save(any(Subscription.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        var result = service.subscribe(travel.getId(), "traveler-1");

        assertThat(result.status()).isEqualTo(SubscriptionStatus.PENDING_PAYMENT);
        assertThat(result.travelId()).isEqualTo(travel.getId());
        assertThat(result.expiresAt()).isEqualTo(now.plusSeconds(15 * 60));
        assertThat(result.amount()).isEqualByComparingTo("100");
        verify(subscriptionRepository).save(any(Subscription.class));
        verify(travelEventOutboxService).enqueueSubscriptionEvent(any(), eq(OutboxEvent.EVENT_TYPE_SUBSCRIPTION_CREATED), any());
    }

    @Test
    void managerCanSubscribeToAnotherManagersPublishedTravel() {
        when(travelRepository.findByIdForUpdate(travel.getId())).thenReturn(Optional.of(travel));
        when(subscriptionRepository.findByTravel_IdAndTravelerIdAndStatus(
                travel.getId(), "manager-2", SubscriptionStatus.PENDING_PAYMENT)).thenReturn(Optional.empty());
        when(subscriptionRepository.existsActive(eq(travel.getId()), eq("manager-2"), any())).thenReturn(false);
        when(subscriptionRepository.countTakenSeats(
                travel.getId(), SubscriptionStatus.CONFIRMED, SubscriptionStatus.PENDING_PAYMENT, now)).thenReturn(0L);
        when(subscriptionRepository.save(any(Subscription.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        var result = service.subscribe(travel.getId(), "manager-2", true);

        assertThat(result.travelerId()).isEqualTo("manager-2");
        assertThat(result.status()).isEqualTo(SubscriptionStatus.PENDING_PAYMENT);
        verify(subscriptionRepository).save(any(Subscription.class));
    }

    @Test
    void managerCannotReadSubscribersOfAnotherManagersTravel() {
        when(travelRepository.findById(travel.getId())).thenReturn(Optional.of(travel));

        assertThatThrownBy(() -> service.listForTravel(travel.getId(), "manager-2", false))
                .isInstanceOf(ApiException.class)
                .extracting("status")
                .isEqualTo(org.springframework.http.HttpStatus.FORBIDDEN);

        verify(travelRepository).findById(travel.getId());
        verify(subscriptionRepository, org.mockito.Mockito.never())
                .findByTravel_IdOrderByCreatedAtDesc(travel.getId());
    }

    @Test
    void managerCannotSubscribeToTheirOwnTravel() {
        when(travelRepository.findByIdForUpdate(travel.getId())).thenReturn(Optional.of(travel));

        assertThatThrownBy(() -> service.subscribe(travel.getId(), "manager-1", true))
                .isInstanceOf(ApiException.class)
                .extracting("status")
                .isEqualTo(org.springframework.http.HttpStatus.FORBIDDEN);

        verify(travelRepository).findByIdForUpdate(travel.getId());
        org.mockito.Mockito.verifyNoInteractions(subscriptionRepository);
    }

    @Test
    void subscribeRejectsDuplicateActiveSubscriptionAndFullTravel() {
        when(travelRepository.findByIdForUpdate(travel.getId())).thenReturn(Optional.of(travel));
        when(subscriptionRepository.findByTravel_IdAndTravelerIdAndStatus(
                travel.getId(), "traveler-1", SubscriptionStatus.PENDING_PAYMENT))
                .thenReturn(Optional.empty());
        when(subscriptionRepository.existsActive(eq(travel.getId()), eq("traveler-1"), any()))
                .thenReturn(true);

        assertThatThrownBy(() -> service.subscribe(travel.getId(), "traveler-1"))
                .isInstanceOf(ApiException.class)
                .hasMessage("You already have an active subscription to this travel");
    }

    @Test
    void subscribeRejectsTravelWithoutCapacity() {
        when(travelRepository.findByIdForUpdate(travel.getId())).thenReturn(Optional.of(travel));
        when(subscriptionRepository.findByTravel_IdAndTravelerIdAndStatus(
                travel.getId(), "traveler-1", SubscriptionStatus.PENDING_PAYMENT))
                .thenReturn(Optional.empty());
        when(subscriptionRepository.existsActive(eq(travel.getId()), eq("traveler-1"), any()))
                .thenReturn(false);
        when(subscriptionRepository.countTakenSeats(
                travel.getId(), SubscriptionStatus.CONFIRMED, SubscriptionStatus.PENDING_PAYMENT, now))
                .thenReturn(2L);

        assertThatThrownBy(() -> service.subscribe(travel.getId(), "traveler-1"))
                .isInstanceOf(ApiException.class)
                .hasMessage("This travel is full");
    }

    @Test
    void subscribeAppliesCooldownAfterRecentUnpaidEnd() {
        when(travelRepository.findByIdForUpdate(travel.getId())).thenReturn(Optional.of(travel));
        when(subscriptionRepository.findByTravel_IdAndTravelerIdAndStatus(
                travel.getId(), "traveler-1", SubscriptionStatus.PENDING_PAYMENT))
                .thenReturn(Optional.empty());
        when(subscriptionRepository.existsActive(eq(travel.getId()), eq("traveler-1"), any()))
                .thenReturn(false);
        when(subscriptionRepository.existsRecentUnpaidEnd(travel.getId(), "traveler-1",
                SubscriptionStatus.EXPIRED, SubscriptionStatus.CANCELLED,
                now.minusSeconds(45 * 60))).thenReturn(true);

        assertThatThrownBy(() -> service.subscribe(travel.getId(), "traveler-1"))
                .isInstanceOfSatisfying(ApiException.class, ex -> {
                    assertThat(ex.getStatus().value()).isEqualTo(429);
                    assertThat(ex).hasMessageContaining("Try again in 45 minutes");
                });
    }

    @Test
    void subscribeRejectsWhenTravelerAlreadyHasThreeActivePaymentHolds() {
        when(travelRepository.findByIdForUpdate(travel.getId())).thenReturn(Optional.of(travel));
        when(subscriptionRepository.findByTravel_IdAndTravelerIdAndStatus(
                travel.getId(), "traveler-1", SubscriptionStatus.PENDING_PAYMENT))
                .thenReturn(Optional.empty());
        when(subscriptionRepository.existsActive(eq(travel.getId()), eq("traveler-1"), any()))
                .thenReturn(false);
        when(subscriptionRepository.countActivePaymentHolds(
                "traveler-1", SubscriptionStatus.PENDING_PAYMENT, now)).thenReturn(3L);

        assertThatThrownBy(() -> service.subscribe(travel.getId(), "traveler-1"))
                .isInstanceOfSatisfying(ApiException.class, ex -> {
                    assertThat(ex.getStatus().value()).isEqualTo(429);
                    assertThat(ex).hasMessageContaining("at most 3");
                });
    }

    @Test
    void stalePendingSubscriptionIsExpiredBeforeCheckingDuplicates() {
        Subscription stale = Subscription.create(travel, "traveler-1", now.minusSeconds(20 * 60));
        stale.setId(UUID.randomUUID());

        when(travelRepository.findByIdForUpdate(travel.getId())).thenReturn(Optional.of(travel));
        when(subscriptionRepository.findByTravel_IdAndTravelerIdAndStatus(
                travel.getId(), "traveler-1", SubscriptionStatus.PENDING_PAYMENT))
                .thenReturn(Optional.of(stale));
        when(subscriptionRepository.existsActive(eq(travel.getId()), eq("traveler-1"), any()))
                .thenReturn(false);
        when(subscriptionRepository.countTakenSeats(
                travel.getId(), SubscriptionStatus.CONFIRMED, SubscriptionStatus.PENDING_PAYMENT, now))
                .thenReturn(0L);
        when(subscriptionRepository.save(any(Subscription.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        var result = service.subscribe(travel.getId(), "traveler-1");

        assertThat(stale.getStatus()).isEqualTo(SubscriptionStatus.EXPIRED);
        assertThat(result.status()).isEqualTo(SubscriptionStatus.PENDING_PAYMENT);
        verify(subscriptionRepository).saveAndFlush(stale);
        verify(travelEventOutboxService).enqueueSubscriptionEvent(
                any(), eq(OutboxEvent.EVENT_TYPE_SUBSCRIPTION_EXPIRED), any());
    }

    @Test
    void confirmPaymentPublishesConfirmationAndIsIdempotent() {
        Subscription subscription = pendingSubscription("traveler-1");
        when(subscriptionRepository.findById(subscription.getId())).thenReturn(Optional.of(subscription));

        assertThat(service.confirmPayment(subscription.getId(), "payment-1")).isTrue();

        assertThat(subscription.getStatus()).isEqualTo(SubscriptionStatus.CONFIRMED);
        assertThat(subscription.getPaymentId()).isEqualTo("payment-1");
        verify(travelEventOutboxService).enqueueSubscriptionEvent(any(), eq(OutboxEvent.EVENT_TYPE_SUBSCRIPTION_CONFIRMED), any());
    }

    @Test
    void paymentForExpiredPendingSubscriptionIsRejectedForPaymentServiceToRefund() {
        Subscription subscription = pendingSubscription("traveler-1");
        subscription.setExpiresAt(now.minusSeconds(1));
        when(subscriptionRepository.findById(subscription.getId())).thenReturn(Optional.of(subscription));

        assertThat(service.confirmPayment(subscription.getId(), "late-payment")).isFalse();

        assertThat(subscription.getStatus()).isEqualTo(SubscriptionStatus.EXPIRED);
        verify(travelEventOutboxService).enqueueSubscriptionEvent(
                any(), eq(OutboxEvent.EVENT_TYPE_SUBSCRIPTION_CANCELLED), any());
    }

    @Test
    void ownerCanCancelSubscriptionButCannotGetAnotherTravelersSubscription() {
        Subscription subscription = pendingSubscription("traveler-1");
        subscription.setId(UUID.randomUUID());
        when(subscriptionRepository.findById(subscription.getId())).thenReturn(Optional.of(subscription));

        var cancelled = service.cancel(subscription.getId(), "traveler-1", false);

        assertThat(cancelled.status()).isEqualTo(SubscriptionStatus.CANCELLED);
        assertThat(subscription.getCancelledBy()).isEqualTo("traveler-1");
        verify(paymentReleaseOutboxService).enqueue(subscription.getId(), "UNPAID_CANCELLED", now);
        verify(travelEventOutboxService).enqueueSubscriptionEvent(any(), eq(OutboxEvent.EVENT_TYPE_SUBSCRIPTION_CANCELLED), any());
    }

    @Test
    void cancellingConfirmedSubscriptionEnqueuesRefundRelease() {
        Subscription subscription = pendingSubscription("traveler-1");
        subscription.confirm("payment-1", now.minusSeconds(60));
        when(subscriptionRepository.findById(subscription.getId())).thenReturn(Optional.of(subscription));

        service.cancel(subscription.getId(), "manager-1", false);

        verify(paymentReleaseOutboxService).enqueue(subscription.getId(), "SUBSCRIPTION_CANCELLED", now);
    }

    @Test
    void expirePendingEnqueuesPaymentReleaseInSameFlow() {
        Subscription subscription = pendingSubscription("traveler-1");
        subscription.setExpiresAt(now.minusSeconds(1));
        when(subscriptionRepository.findByStatusAndExpiresAtBefore(SubscriptionStatus.PENDING_PAYMENT, now))
                .thenReturn(List.of(subscription));
        when(subscriptionRepository.saveAndFlush(subscription)).thenReturn(subscription);

        assertThat(service.expirePending()).isEqualTo(1);

        verify(paymentReleaseOutboxService).enqueue(subscription.getId(), "UNPAID_CANCELLED", now);
        verify(travelEventOutboxService).enqueueSubscriptionEvent(
                any(), eq(OutboxEvent.EVENT_TYPE_SUBSCRIPTION_EXPIRED), any());
    }

    @Test
    void cancelAllForTravelEnqueuesReleaseForEveryActiveSubscription() {
        Subscription confirmed = pendingSubscription("traveler-1");
        confirmed.confirm("payment-1", now.minusSeconds(60));
        Subscription pending = pendingSubscription("traveler-2");
        when(subscriptionRepository.findByTravel_IdAndStatusIn(travel.getId(),
                List.of(SubscriptionStatus.PENDING_PAYMENT, SubscriptionStatus.CONFIRMED)))
                .thenReturn(List.of(confirmed, pending));

        assertThat(service.cancelAllForTravel(travel.getId(), "manager-1")).isEqualTo(2);

        verify(paymentReleaseOutboxService).enqueue(confirmed.getId(), "SUBSCRIPTION_CANCELLED", now);
        verify(paymentReleaseOutboxService).enqueue(pending.getId(), "UNPAID_CANCELLED", now);
    }

    @Test
    void managerCannotCancelSubscriptionAfterTravelEnds() {
        travel.setEndDate(LocalDate.of(2026, 1, 9));
        Subscription subscription = pendingSubscription("traveler-1");
        subscription.confirm("payment-1", now.minusSeconds(60));
        when(subscriptionRepository.findById(subscription.getId())).thenReturn(Optional.of(subscription));

        assertThatThrownBy(() -> service.cancel(subscription.getId(), "manager-1", false))
                .isInstanceOf(ApiException.class)
                .hasMessage("This travel has ended and can no longer be cancelled");
        assertThat(subscription.getStatus()).isEqualTo(SubscriptionStatus.CONFIRMED);
    }

    @Test
    void cancellingAllSubscriptionsAfterTravelEndsIsRejected() {
        travel.setEndDate(LocalDate.of(2026, 1, 9));
        Subscription subscription = pendingSubscription("traveler-1");
        subscription.confirm("payment-1", now.minusSeconds(60));
        when(subscriptionRepository.findByTravel_IdAndStatusIn(travel.getId(),
                List.of(SubscriptionStatus.PENDING_PAYMENT, SubscriptionStatus.CONFIRMED)))
                .thenReturn(List.of(subscription));

        assertThatThrownBy(() -> service.cancelAllForTravel(travel.getId(), "manager-1"))
                .isInstanceOf(ApiException.class)
                .hasMessage("This travel has ended and can no longer be cancelled");
        assertThat(subscription.getStatus()).isEqualTo(SubscriptionStatus.CONFIRMED);
    }

    @Test
    void availabilityReportsCapacityTakenAndRemainingSeats() {
        when(travelRepository.findById(travel.getId())).thenReturn(Optional.of(travel));
        when(subscriptionRepository.countTakenSeats(
                travel.getId(), SubscriptionStatus.CONFIRMED, SubscriptionStatus.PENDING_PAYMENT, now))
                .thenReturn(1L);

        var availability = service.availability(travel.getId());

        assertThat(availability.capacity()).isEqualTo(2);
        assertThat(availability.taken()).isEqualTo(1);
        assertThat(availability.available()).isEqualTo(1);
    }

    private Subscription pendingSubscription(String travelerId) {
        Subscription subscription = Subscription.create(travel, travelerId, now);
        subscription.setId(UUID.randomUUID());
        return subscription;
    }
}
