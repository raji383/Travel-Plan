package travel_plan.payment.service;

import java.time.Clock;
import java.time.Instant;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import travel_plan.payment.config.ChargeCurrencyConverter;
import travel_plan.payment.config.PaymentProperties;
import travel_plan.payment.dto.feignclient.RefundOutcome;
import travel_plan.payment.dto.feignclient.SubscriptionPaymentInfo;
import travel_plan.payment.dto.feignclient.TravelConfirmation;
import travel_plan.payment.dto.paypal.CaptureResult;
import travel_plan.payment.dto.paypal.OrderCommand;
import travel_plan.payment.dto.paypal.ProviderOrder;
import travel_plan.payment.dto.paypal.RefundResult;
import travel_plan.payment.dto.request.CreatePaymentRequest;
import travel_plan.payment.dto.request.ProviderOption;
import travel_plan.payment.dto.response.PaymentResponse;
import travel_plan.payment.exception.ApiException;
import travel_plan.payment.helpers.PaymentProcessor;
import travel_plan.payment.helpers.PaymentProcessorRegistry;
import travel_plan.payment.client.TravelClient;
import travel_plan.payment.model.Payment;
import travel_plan.payment.model.enums.PaymentMethod;
import travel_plan.payment.model.enums.PaymentProvider;
import travel_plan.payment.model.enums.PaymentStatus;
import travel_plan.payment.repository.PaymentGatewayRepository;
import travel_plan.payment.repository.PaymentRepository;

@Service
@RequiredArgsConstructor
@Slf4j
public class PaymentService {
    private final EarningService earnings;
    private static final Set<PaymentStatus> ACTIVE = EnumSet.of(PaymentStatus.CREATED, PaymentStatus.PROCESSING,
            PaymentStatus.SUCCEEDED);

    private static final Set<PaymentStatus> RELEASABLE = EnumSet.of(PaymentStatus.CREATED, PaymentStatus.SUCCEEDED,
            PaymentStatus.REFUND_PENDING, PaymentStatus.REFUND_FAILED);

    private static final Map<PaymentProvider, Set<PaymentMethod>> SUPPORTED = Map.of(
            PaymentProvider.PAYPAL, EnumSet.of(PaymentMethod.PAYPAL, PaymentMethod.CARD));

    private final PaymentRepository paymentRepository;
    private final PaymentGatewayRepository gatewayRepository;
    private final PaymentProcessorRegistry processors;
    private final TravelClient travelClient;
    private final ChargeCurrencyConverter converter;
    private final PaymentProperties props;
    private final TransactionTemplate tx;
    private final Clock clock;

    // =====================================================================
    // Read
    // =====================================================================

    @Transactional(readOnly = true)
    public List<ProviderOption> availableProviders() {
        return gatewayRepository.findByEnvironmentAndEnabledTrue(props.environment()).stream()
                .filter(g -> SUPPORTED.containsKey(g.getProvider()) && processors.supports(g.getProvider()))
                .map(g -> new ProviderOption(g.getProvider(), g.getDisplayName(), SUPPORTED.get(g.getProvider())))
                .toList();
    }

    @Transactional(readOnly = true)
    public PaymentResponse get(UUID id, String userId, boolean admin) {
        Payment p = load(id);
        assertOwnerOrAdmin(p, userId, admin);
        return PaymentResponse.from(p);
    }

    @Transactional(readOnly = true)
    public List<PaymentResponse> listMine(String userId) {
        return paymentRepository.findByTravelerIdOrderByCreatedAtDesc(userId)
                .stream().map(PaymentResponse::from).toList();
    }

    // =====================================================================
    // Create: step 1 of the checkout
    // =====================================================================

    public PaymentResponse createPayment(String userId, CreatePaymentRequest req) {
        PaymentProvider provider = req.provider();

        if (!SUPPORTED.getOrDefault(provider, Set.of()).contains(req.method())) {
            throw ApiException.badRequest("Method " + req.method() + " is not supported by " + provider);
        }

        if (!gatewayRepository.existsByProviderAndEnvironmentAndEnabledTrue(provider, props.environment())) {
            throw ApiException.conflict("This payment method is currently unavailable");
        }
        PaymentProcessor processor = processors.get(provider);

        // 1. the price and the owner come from the travel-service, never from the
        // browser
        SubscriptionPaymentInfo sub = travelClient.getPaymentInfo(req.subscriptionId());
        if (!sub.travelerId().equals(userId)) {
            throw ApiException.forbidden("This subscription is not yours");
        }
        boolean awaitingPayment = "PENDING_PAYMENT".equals(sub.status())
                && sub.expiresAt() != null && sub.expiresAt().isAfter(clock.instant());
        if (!awaitingPayment) {
            throw ApiException.conflict("This subscription is not waiting for a payment");
        }
        if (sub.amount().signum() <= 0) {
            throw ApiException.badRequest("Nothing to pay for this subscription");
        }

        // 2. reuse or replace an existing attempt
        for (Payment existing : paymentRepository.findBySubscriptionIdAndStatusIn(sub.subscriptionId(), ACTIVE)) {
            if (existing.getStatus() == PaymentStatus.SUCCEEDED || existing.getStatus() == PaymentStatus.PROCESSING) {
                throw ApiException.conflict("A payment is already in progress or completed for this subscription");
            }
            if (existing.getProvider() == provider && existing.getMethod() == req.method()) {
                return withApproval(existing);
            }
            cancelUnpaid(existing); // traveler changed method
        }

        // 3. save first, so the unique index stops a concurrent second request
        var conv = converter.toChargeCurrency(sub.amount(), sub.currency());
        Payment draft = Payment.create(sub.subscriptionId(), sub.travelId(), userId,
                provider, req.method(), conv.amount(), conv.currency());
        draft.setManagerId(sub.managerId());
        draft.setTravelEndDate(sub.travelEndDate());
        if (conv.rate() != null) {
            draft.setOriginalAmount(sub.amount());
            draft.setOriginalCurrency(sub.currency());
            draft.setExchangeRate(conv.rate());
        }

        Payment saved;
        try {
            saved = tx.execute(s -> paymentRepository.saveAndFlush(draft));
        } catch (DataIntegrityViolationException e) {
            return paymentRepository.findBySubscriptionIdAndStatusIn(sub.subscriptionId(), ACTIVE).stream()
                    .findFirst().map(this::withApproval)
                    .orElseThrow(() -> ApiException.conflict("A payment is already in progress"));
        }

        // 4. create the order at the provider (outside any DB transaction)
        try {
            ProviderOrder order = processor.createOrder(new OrderCommand(
                    saved.getId(),
                    saved.getTravelId(),
                    saved.getAmount(),
                    saved.getCurrency(),
                    "Travel Plan subscription",
                    saved.getIdempotencyKey(),
                    saved.getMethod()));
            return withApproval(update(saved.getId(), p -> p.setProviderOrderId(order.orderId())));
        } catch (RuntimeException e) {
            log.error("Could not create {} order for payment {}", provider, saved.getId(), e);
            update(saved.getId(), p -> p.markFailed("Could not create the order"));
            throw ApiException.badGateway("The payment provider is not available, try again");
        }
    }

    // =====================================================================
    // Capture: step 2, after the buyer approved (PayPal onApprove)
    // =====================================================================

    public PaymentResponse capture(UUID paymentId, String userId) {
        Payment p = load(paymentId);
        assertOwnerOrAdmin(p, userId, false);
        return doCapture(p);
    }

    private PaymentResponse doCapture(Payment p) {
        if (p.getStatus() == PaymentStatus.SUCCEEDED) { // repeated call: be idempotent
            notifyTravel(p);
            return PaymentResponse.from(p);
        }
        if (p.getStatus() != PaymentStatus.CREATED && p.getStatus() != PaymentStatus.PROCESSING) {
            throw ApiException.conflict("Payment is " + p.getStatus());
        }
        if (p.getProviderOrderId() == null) {
            throw ApiException.conflict("Payment has no provider order");
        }
        final UUID id = p.getId();
        if (p.getStatus() == PaymentStatus.CREATED) {
            p = update(id, Payment::markProcessing);
        }

        CaptureResult result;
        try {
            result = processors.get(p.getProvider()).capture(p.getProviderOrderId(), p.getIdempotencyKey());
        } catch (RuntimeException e) {
            // unknown outcome: stay PROCESSING, the reconciliation job will ask again
            // safely
            log.error("Capture of payment {} could not be completed", id, e);
            throw ApiException.badGateway("We could not reach the payment provider. We are verifying your payment.");
        }
        return applyCaptureResult(p, result);
    }

    // shared by the capture endpoint, the reconciliation job and (later) the
    // webhooks
    private PaymentResponse applyCaptureResult(Payment p, CaptureResult r) {
        final UUID id = p.getId();

        switch (r.status()) {
            case PENDING:
                return PaymentResponse.from(p); // under provider review: webhook or job will finish it
            case FAILED:
                return PaymentResponse.from(update(id, x -> x.markFailed(r.failureReason())));
            case NOT_APPROVED:
                update(id, Payment::backToCreated);
                throw ApiException.conflict("The payment is not approved yet. Approve it in PayPal first.");
            default:
                break;
        }

        boolean sameAmount = p.getAmount().compareTo(r.amount()) == 0
                && p.getCurrency().equalsIgnoreCase(r.currency());
        if (!sameAmount) {
            log.error("Amount mismatch on payment {}: expected {} {}, captured {} {}",
                    id, p.getAmount(), p.getCurrency(), r.amount(), r.currency());
            update(id, x -> x.markSucceeded(r.captureId(), clock.instant()));
            update(id, x -> x.markTravelNotified(clock.instant())); // never tell Travel
            PaymentResponse refund = refund(id, "AMOUNT_MISMATCH");
            String message = refund.status() == PaymentStatus.REFUNDED
                    ? "Payment verification failed. You have been refunded."
                    : "Payment verification failed. Your refund is being retried.";
            throw ApiException.conflict(message);
        }

        Payment done = update(id, x -> x.markSucceeded(r.captureId(), clock.instant()));
        notifyTravel(done);
        return PaymentResponse.from(paymentRepository.findById(id).orElse(done));
    }

    // =====================================================================
    // Tell the travel-service that the money arrived
    // =====================================================================

    void notifyTravel(Payment p) {
        if (p.getTravelNotifiedAt() != null)
            return;
        final UUID id = p.getId();

        TravelConfirmation confirmation;
        try {
            confirmation = travelClient.confirm(p.getSubscriptionId(), id);
        } catch (RuntimeException e) {
            update(id, Payment::recordNotifyFailure);
            log.warn("Could not notify the travel service for payment {}, will retry", id, e);
            return;
        }

        update(id, x -> {
            x.markTravelNotified(clock.instant());
            if (confirmation.confirmed())
                earnings.record(x);
        });
        if (!confirmation.confirmed()) {
            // paid too late, or the subscription was cancelled meanwhile: give the money
            // back
            log.warn("Travel refused payment {} ({}): refunding", id, confirmation.reason());
            refund(id, "SUBSCRIPTION_NOT_PENDING");
        }
    }

    // =====================================================================
    // Refunds and releases (called by the travel-service)
    // =====================================================================

    /**
     * Called when a subscription is cancelled, expired, or its travel is cancelled.
     */
    public RefundOutcome releaseSubscription(UUID subscriptionId, String reason) {
        List<Payment> payments = paymentRepository.findBySubscriptionIdAndStatusIn(subscriptionId, RELEASABLE);
        if (payments.isEmpty())
            return RefundOutcome.NOTHING_TO_DO;
        // a PROCESSING payment is left alone on purpose: when its capture ends,
        // the travel-service refuses it and notifyTravel() refunds it

        RefundOutcome outcome = RefundOutcome.UNPAID_CANCELLED;
        for (Payment p : payments) {
            if (p.getStatus() == PaymentStatus.CREATED) {
                cancelUnpaid(p);
            } else {
                PaymentResponse r = refund(p.getId(), reason);
                outcome = r.status() == PaymentStatus.REFUNDED
                        ? RefundOutcome.REFUNDED
                        : RefundOutcome.REFUND_RETRY_SCHEDULED;
            }
        }
        return outcome;
    }

    public PaymentResponse refund(UUID paymentId, String reason) {
        Payment p = load(paymentId);
        if (p.getStatus() == PaymentStatus.REFUNDED)
            return PaymentResponse.from(p);

        final UUID id = p.getId();
        p = update(id, x -> {
            x.startRefund();
            earnings.reverse(x.getId());
        });
        String refundKey = p.getIdempotencyKey() + "-refund"; // same key on every retry

        RefundResult result;
        try {
            result = processors.get(p.getProvider())
                    .refund(p.getProviderCaptureId(), p.getAmount(), p.getCurrency(), refundKey);
        } catch (RuntimeException e) {
            log.error("Refund of payment {} ({}) could not be completed", id, reason, e);
            update(id, x -> x.markRefundFailed("Provider unreachable"));
            throw ApiException.badGateway("Refund could not be sent yet, it will be retried");
        }

        if (result.accepted()) {
            log.info("Payment {} refunded ({})", id, reason);
            return PaymentResponse.from(update(id, x -> x.markRefunded(result.refundId(), clock.instant())));
        }
        return PaymentResponse.from(update(id, x -> x.markRefundFailed(result.failureReason())));
    }

    private void cancelUnpaid(Payment p) {
        update(p.getId(), Payment::cancel);
        try {
            processors.get(p.getProvider()).cancel(p.getProviderOrderId());
        } catch (RuntimeException e) {
            log.warn("Provider cancel failed for payment {}", p.getId());
        }
    }

    // =====================================================================
    // Jobs
    // =====================================================================

    /** Succeeded payments that Travel never heard about. */
    public void retryTravelNotifications() {
        Instant before = clock.instant().minusSeconds(30);
        paymentRepository.findUnnotified(PaymentStatus.SUCCEEDED, before, props.maxNotifyAttempts())
                .forEach(p -> safely("notify", p, () -> notifyTravel(p)));
    }

    /**
     * Captures whose outcome we never learned: ask PayPal again (same idempotency
     * key).
     */
    public void reconcileProcessing() {
        Instant before = clock.instant().minusSeconds(120);
        paymentRepository.findByStatusInAndUpdatedAtBefore(EnumSet.of(PaymentStatus.PROCESSING), before)
                .forEach(p -> safely("reconcile", p, () -> doCapture(p)));
    }

    public void retryRefunds() {
        Instant before = clock.instant().minusSeconds(60);
        paymentRepository.findByStatusInAndUpdatedAtBefore(
                EnumSet.of(PaymentStatus.REFUND_PENDING, PaymentStatus.REFUND_FAILED), before)
                .forEach(p -> safely("refund retry", p, () -> refund(p.getId(), "RETRY")));
    }

    // =====================================================================
    // Helpers
    // =====================================================================

    private Payment load(UUID id) {
        return paymentRepository.findById(id).orElseThrow(() -> ApiException.notFound("Payment not found"));
    }

    private void assertOwnerOrAdmin(Payment p, String userId, boolean admin) {
        if (!admin && !p.isOwnedBy(userId))
            throw ApiException.forbidden("Not allowed");
    }

    /** One short transaction: load, change through the entity, save. */
    private Payment update(UUID id, Consumer<Payment> change) {
        return tx.execute(status -> {
            Payment p = paymentRepository.findById(id)
                    .orElseThrow(() -> ApiException.notFound("Payment not found"));
            change.accept(p);
            return paymentRepository.save(p);
        });
    }

    private void safely(String what, Payment p, Runnable action) {
        try {
            action.run();
        } catch (RuntimeException e) {
            log.warn("Job '{}' failed for payment {}: {}", what, p.getId(), e.getMessage());
        }

    }

    private PaymentResponse withApproval(Payment p) {
        PaymentResponse r = PaymentResponse.from(p);
        if (p.getStatus() == PaymentStatus.CREATED && p.getProviderOrderId() != null) {
            String url = processors.get(p.getProvider()).approvalUrl(p.getProviderOrderId());
            return r.withApproveUrl(url);
        }
        return r;
    }
}
