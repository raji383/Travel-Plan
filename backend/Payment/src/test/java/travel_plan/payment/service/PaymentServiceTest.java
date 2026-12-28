package travel_plan.payment.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionTemplate;

import travel_plan.payment.config.ChargeCurrencyConverter;
import travel_plan.payment.config.PaymentProperties;
import travel_plan.payment.dto.feignclient.SubscriptionPaymentInfo;
import travel_plan.payment.dto.feignclient.TravelConfirmation;
import travel_plan.payment.dto.paypal.CaptureResult;
import travel_plan.payment.dto.paypal.CaptureStatus;
import travel_plan.payment.dto.paypal.ProviderOrder;
import travel_plan.payment.dto.paypal.RefundResult;
import travel_plan.payment.dto.request.CreatePaymentRequest;
import travel_plan.payment.dto.response.PaymentMethodStat;
import travel_plan.payment.exception.ApiException;
import travel_plan.payment.helpers.PaymentProcessor;
import travel_plan.payment.helpers.PaymentProcessorRegistry;
import travel_plan.payment.client.TravelClient;
import travel_plan.payment.model.Payment;
import travel_plan.payment.model.enums.PaymentEnvironment;
import travel_plan.payment.model.enums.PaymentMethod;
import travel_plan.payment.model.enums.PaymentProvider;
import travel_plan.payment.model.enums.PaymentStatus;
import travel_plan.payment.repository.PaymentGatewayRepository;
import travel_plan.payment.repository.PaymentRepository;

@ExtendWith(MockitoExtension.class)
class PaymentServiceTest {

    private static final UUID SUBSCRIPTION_ID = UUID.randomUUID();
    private static final UUID TRAVEL_ID = UUID.randomUUID();
    private static final UUID PAYMENT_ID = UUID.randomUUID();
    private static final Instant NOW = Instant.parse("2026-01-01T10:00:00Z");

    @Mock private PaymentRepository paymentRepository;
    @Mock private PaymentGatewayRepository gatewayRepository;
    @Mock private PaymentProcessorRegistry processors;
    @Mock private TravelClient travelClient;
    @Mock private ChargeCurrencyConverter converter;
    @Mock private TransactionTemplate transactionTemplate;
    @Mock private PaymentProcessor processor;
    @Mock private EarningService earningService;

    private PaymentService service;
    private AtomicReference<Payment> storedPayment;

    @Test
    void statsMineChoosesTheMostUsedCapturedMethodAndUsesRecencyToBreakTies() {
        when(paymentRepository.findCapturedMethodStats("traveler-1")).thenReturn(List.of(
                new PaymentMethodStat(PaymentMethod.CARD, 2, Instant.parse("2026-01-01T09:00:00Z")),
                new PaymentMethodStat(PaymentMethod.PAYPAL, 2, Instant.parse("2026-01-01T09:30:00Z"))));

        var stats = service.statsMine("traveler-1");

        assertThat(stats.preferredPaymentMethod()).isEqualTo(PaymentMethod.PAYPAL);
    }

    @Test
    void statsMineReturnsTheOnlyMethodWithTheHighestCapturedPaymentCount() {
        when(paymentRepository.findCapturedMethodStats("traveler-1")).thenReturn(List.of(
                new PaymentMethodStat(PaymentMethod.CARD, 3, Instant.parse("2025-12-30T09:00:00Z")),
                new PaymentMethodStat(PaymentMethod.PAYPAL, 1, Instant.parse("2026-01-01T09:30:00Z"))));

        assertThat(service.statsMine("traveler-1").preferredPaymentMethod()).isEqualTo(PaymentMethod.CARD);
    }

    @Test
    void statsMineReturnsNullWhenTheUserHasNoCapturedPayments() {
        when(paymentRepository.findCapturedMethodStats("new-traveler")).thenReturn(List.of());

        assertThat(service.statsMine("new-traveler").preferredPaymentMethod()).isNull();
    }

    @Test
    void statsMineScopesTheAggregateQueryToTheRequestedUser() {
        when(paymentRepository.findCapturedMethodStats("traveler-1")).thenReturn(List.of());

        service.statsMine("traveler-1");

        org.mockito.Mockito.verify(paymentRepository).findCapturedMethodStats("traveler-1");
    }

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);
        service = new PaymentService(earningService, paymentRepository, gatewayRepository, processors, travelClient,
                converter, new PaymentProperties(PaymentEnvironment.SANDBOX, "USD", Map.of("MAD",
                        new BigDecimal("0.10")), "test-token", 10, "http://localhost:3000"), transactionTemplate, clock);

        storedPayment = new AtomicReference<>();
        lenient().when(transactionTemplate.execute(any())).thenAnswer(invocation -> {
            TransactionCallback<?> callback = invocation.getArgument(0);
            return callback.doInTransaction(mock(TransactionStatus.class));
        });
        lenient().when(paymentRepository.findById(any())).thenAnswer(invocation ->
                Optional.ofNullable(storedPayment.get()));
        lenient().when(paymentRepository.save(any())).thenAnswer(invocation -> {
            Payment payment = invocation.getArgument(0);
            storedPayment.set(payment);
            return payment;
        });
        lenient().when(processors.get(PaymentProvider.PAYPAL)).thenReturn(processor);
    }

    @Test
    void createsProviderOrderUsingTravelOwnedPriceAndIdempotencyKey() {
        when(gatewayRepository.existsByProviderAndEnvironmentAndEnabledTrue(
                PaymentProvider.PAYPAL, PaymentEnvironment.SANDBOX)).thenReturn(true);
        when(travelClient.getPaymentInfo(SUBSCRIPTION_ID)).thenReturn(subscription("traveler-1"));
        when(paymentRepository.findBySubscriptionIdAndStatusIn(any(), any())).thenReturn(List.of());
        when(converter.toChargeCurrency(new BigDecimal("100.00"), "MAD"))
                .thenReturn(new ChargeCurrencyConverter.Conversion(
                        new BigDecimal("10.00"), "USD", new BigDecimal("0.10")));
        when(paymentRepository.saveAndFlush(any())).thenAnswer(invocation -> {
            Payment saved = invocation.getArgument(0);
            saved.setId(PAYMENT_ID);
            storedPayment.set(saved);
            return saved;
        });
        when(processor.createOrder(any())).thenReturn(new ProviderOrder("order-1"));

        var response = service.createPayment("traveler-1",
                new CreatePaymentRequest(SUBSCRIPTION_ID, PaymentMethod.PAYPAL, PaymentProvider.PAYPAL));

        assertThat(response.status()).isEqualTo(PaymentStatus.CREATED);
        assertThat(response.amount()).isEqualByComparingTo("10.00");
        assertThat(storedPayment.get().getProviderOrderId()).isEqualTo("order-1");
        assertThat(storedPayment.get().getOriginalCurrency()).isEqualTo("MAD");
        assertThat(storedPayment.get().getManagerId()).isEqualTo("manager-1");
        assertThat(storedPayment.get().getTravelEndDate()).isEqualTo(LocalDate.of(2027, 6, 1));
    }

    @Test
    void rejectsAnotherTravelersSubscriptionBeforeCreatingPayment() {
        when(gatewayRepository.existsByProviderAndEnvironmentAndEnabledTrue(
                PaymentProvider.PAYPAL, PaymentEnvironment.SANDBOX)).thenReturn(true);
        when(travelClient.getPaymentInfo(SUBSCRIPTION_ID)).thenReturn(subscription("someone-else"));

        assertThatThrownBy(() -> service.createPayment("traveler-1",
                new CreatePaymentRequest(SUBSCRIPTION_ID, PaymentMethod.PAYPAL, PaymentProvider.PAYPAL)))
                .isInstanceOf(ApiException.class)
                .satisfies(error -> assertThat(((ApiException) error).getStatus())
                        .isEqualTo(HttpStatus.FORBIDDEN));
    }

    @Test
    void capturesAndNotifiesTravelOnlyAfterProviderConfirmsTheAmount() {
        Payment payment = payment(PaymentStatus.CREATED);
        payment.setProviderOrderId("order-1");
        storedPayment.set(payment);
        when(processor.capture("order-1", payment.getIdempotencyKey()))
                .thenReturn(new CaptureResult(CaptureStatus.COMPLETED, "capture-1",
                        new BigDecimal("10.00"), "USD", null));
        when(travelClient.confirm(SUBSCRIPTION_ID, PAYMENT_ID))
                .thenReturn(new TravelConfirmation(true, null));

        var response = service.capture(PAYMENT_ID, "traveler-1");

        assertThat(response.status()).isEqualTo(PaymentStatus.SUCCEEDED);
        assertThat(storedPayment.get().getTravelNotifiedAt()).isEqualTo(NOW);
    }

    @Test
    void mismatchedProviderAmountIsRefundedAndNeverConfirmedWithTravel() {
        Payment payment = payment(PaymentStatus.CREATED);
        payment.setProviderOrderId("order-1");
        storedPayment.set(payment);
        when(processor.capture("order-1", payment.getIdempotencyKey()))
                .thenReturn(new CaptureResult(CaptureStatus.COMPLETED, "capture-1",
                        new BigDecimal("11.00"), "USD", null));
        when(processor.refund("capture-1", new BigDecimal("10.00"), "USD",
                payment.getIdempotencyKey() + "-refund"))
                .thenReturn(new RefundResult(true, "refund-1", null));

        assertThatThrownBy(() -> service.capture(PAYMENT_ID, "traveler-1"))
                .isInstanceOf(ApiException.class)
                .satisfies(error -> {
                    ApiException apiException = (ApiException) error;
                    assertThat(apiException.getStatus()).isEqualTo(HttpStatus.CONFLICT);
                    assertThat(apiException.getMessage()).contains("refunded");
                });

        assertThat(storedPayment.get().getStatus()).isEqualTo(PaymentStatus.REFUNDED);
        assertThat(storedPayment.get().getTravelNotifiedAt()).isEqualTo(NOW);
    }

    @Test
    void leavesUnknownCaptureOutcomesProcessingForReconciliation() {
        Payment payment = payment(PaymentStatus.CREATED);
        payment.setProviderOrderId("order-1");
        storedPayment.set(payment);
        when(processor.capture("order-1", payment.getIdempotencyKey()))
                .thenThrow(new IllegalStateException("provider timeout"));

        assertThatThrownBy(() -> service.capture(PAYMENT_ID, "traveler-1"))
                .isInstanceOf(ApiException.class)
                .satisfies(error -> assertThat(((ApiException) error).getStatus())
                        .isEqualTo(HttpStatus.BAD_GATEWAY));
        assertThat(storedPayment.get().getStatus()).isEqualTo(PaymentStatus.PROCESSING);
    }

        @Test
        void leavesPendingCaptureProcessingWithoutNotifyingTravel() {
                Payment payment = payment(PaymentStatus.PROCESSING);
                payment.setProviderOrderId("order-1");
                storedPayment.set(payment);
                when(processor.capture("order-1", payment.getIdempotencyKey()))
                                .thenReturn(CaptureResult.pending());

                var response = service.capture(PAYMENT_ID, "traveler-1");

                assertThat(response.status()).isEqualTo(PaymentStatus.PROCESSING);
                assertThat(storedPayment.get().getStatus()).isEqualTo(PaymentStatus.PROCESSING);
                org.mockito.Mockito.verifyNoInteractions(travelClient);
        }

    @Test
    void restoresCreatedStatusWhenPayPalRequiresApproval() {
        Payment payment = payment(PaymentStatus.CREATED);
        payment.setProviderOrderId("order-1");
        storedPayment.set(payment);
        when(processor.capture("order-1", payment.getIdempotencyKey()))
                .thenReturn(CaptureResult.notApproved());

        assertThatThrownBy(() -> service.capture(PAYMENT_ID, "traveler-1"))
                .isInstanceOf(ApiException.class)
                .satisfies(error -> assertThat(((ApiException) error).getStatus())
                        .isEqualTo(HttpStatus.CONFLICT));

        assertThat(storedPayment.get().getStatus()).isEqualTo(PaymentStatus.CREATED);
    }

    @Test
    void marksDeclinedCaptureFailedWithoutNotifyingTravel() {
        Payment payment = payment(PaymentStatus.CREATED);
        payment.setProviderOrderId("order-1");
        storedPayment.set(payment);
        when(processor.capture("order-1", payment.getIdempotencyKey()))
                .thenReturn(CaptureResult.failed("declined"));

        var response = service.capture(PAYMENT_ID, "traveler-1");

        assertThat(response.status()).isEqualTo(PaymentStatus.FAILED);
        assertThat(storedPayment.get().getFailureReason()).isEqualTo("declined");
        org.mockito.Mockito.verifyNoInteractions(travelClient);
    }

    @Test
    void returnsAlreadyRefundedPaymentWithoutCallingProvider() {
        Payment payment = payment(PaymentStatus.REFUNDED);
        storedPayment.set(payment);

        var response = service.refund(PAYMENT_ID, "RETRY");

        assertThat(response.status()).isEqualTo(PaymentStatus.REFUNDED);
        org.mockito.Mockito.verifyNoInteractions(processor);
    }

    @Test
    void cancelsUnpaidSubscriptionPaymentsAndReturnsNothingForEmptySubscriptions() {
        Payment payment = payment(PaymentStatus.CREATED);
        payment.setProviderOrderId("order-1");
        storedPayment.set(payment);
        when(paymentRepository.findBySubscriptionIdAndStatusIn(SUBSCRIPTION_ID,
                java.util.EnumSet.of(PaymentStatus.CREATED, PaymentStatus.SUCCEEDED,
                        PaymentStatus.REFUND_PENDING, PaymentStatus.REFUND_FAILED)))
                .thenAnswer(invocation -> payment.getStatus() == PaymentStatus.CANCELLED
                        ? List.of()
                        : List.of(payment));

        var cancelled = service.releaseSubscription(SUBSCRIPTION_ID, "SUBSCRIPTION_CANCELLED");
        var empty = service.releaseSubscription(SUBSCRIPTION_ID, "SUBSCRIPTION_CANCELLED");

        assertThat(cancelled).isEqualTo(travel_plan.payment.dto.feignclient.RefundOutcome.UNPAID_CANCELLED);
        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.CANCELLED);
        assertThat(empty).isEqualTo(travel_plan.payment.dto.feignclient.RefundOutcome.NOTHING_TO_DO);
        org.mockito.Mockito.verify(processor).cancel("order-1");
    }

    private static SubscriptionPaymentInfo subscription(String travelerId) {
        return new SubscriptionPaymentInfo(SUBSCRIPTION_ID, TRAVEL_ID, travelerId,
                "PENDING_PAYMENT", new BigDecimal("100.00"), "MAD", NOW.plusSeconds(600),
                "manager-1", LocalDate.of(2027, 6, 1));
    }

    private static Payment payment(PaymentStatus status) {
        Payment payment = Payment.create(SUBSCRIPTION_ID, TRAVEL_ID, "traveler-1",
                PaymentProvider.PAYPAL, PaymentMethod.PAYPAL, new BigDecimal("10.00"), "USD");
        payment.setId(PAYMENT_ID);
        payment.setStatus(status);
        return payment;
    }
}
