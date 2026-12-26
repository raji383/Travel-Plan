package travel_plan.payment.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.nio.charset.StandardCharsets;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentMatchers;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionTemplate;

import travel_plan.payment.client.PayPalClient;
import travel_plan.payment.dto.paypal.PayPalCreatePayoutResponse;
import travel_plan.payment.dto.paypal.PayPalPayoutDetailsResponse;
import travel_plan.payment.model.ManagerEarning;
import travel_plan.payment.model.ManagerPayout;
import travel_plan.payment.model.Payment;
import travel_plan.payment.model.enums.EarningStatus;
import travel_plan.payment.model.enums.PaymentMethod;
import travel_plan.payment.model.enums.PaymentProvider;
import travel_plan.payment.model.enums.PayoutStatus;
import travel_plan.payment.repository.ManagerEarningRepository;
import travel_plan.payment.repository.ManagerPayoutRepository;
import travel_plan.payment.service.client.UserClient;

@ExtendWith(MockitoExtension.class)
class PayoutServiceTest {

    private static final UUID EARNING_ID = UUID.fromString("48d5b972-6d51-4e8d-a397-c560ef05ea8f");
    private static final UUID PAYOUT_ID = UUID.fromString("81de5ef7-437e-4d4a-9b68-0df801473b84");
    private static final String MANAGER_ID = "manager-123";
    private static final String MANAGER_EMAIL = "manager@example.test";
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 24);

    @Mock
    private ManagerEarningRepository earningRepository;
    @Mock
    private ManagerPayoutRepository payoutRepository;
    @Mock
    private UserClient userClient;
    @Mock
    private PayPalClient payPalClient;
    @Mock
    private TransactionTemplate tx;

    private PayoutService service;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(Instant.parse("2026-12-24T12:00:00Z"), ZoneOffset.UTC);
        service = new PayoutService(earningRepository, payoutRepository, userClient, payPalClient, tx, clock);
        ReflectionTestUtils.setField(service, "payoutsEnabled", true);
    }

    private void runTransactionCallbacks() {
        lenient().when(tx.execute(ArgumentMatchers.<TransactionCallback<Object>>any())).thenAnswer(invocation -> {
            TransactionCallback<?> callback = invocation.getArgument(0);
            return callback.doInTransaction(mock(TransactionStatus.class));
        });
        doAnswer(invocation -> {
            Consumer<TransactionStatus> action = invocation.getArgument(0);
            action.accept(mock(TransactionStatus.class));
            return null;
        }).when(tx).executeWithoutResult(any());
    }

    @Test
    void paysManagerForEndedTravelAndMarksEarningPaidAfterPayPalSuccess() {
        runTransactionCallbacks();
        ManagerEarning earning = earning(TODAY.minusDays(1));
        ManagerPayout payout = ManagerPayout.create(
                MANAGER_ID, MANAGER_EMAIL, new BigDecimal("90.00"), "USD");
        ReflectionTestUtils.setField(payout, "id", PAYOUT_ID);

        when(earningRepository.findByStatusAndTravelEndDateBefore(EarningStatus.PENDING, TODAY))
                .thenReturn(List.of(earning));
        when(userClient.getPaypalEmail(MANAGER_ID)).thenReturn(Optional.of(MANAGER_EMAIL));
        when(earningRepository.findAllById(List.of(EARNING_ID))).thenReturn(List.of(earning));
        when(payoutRepository.saveAndFlush(any(ManagerPayout.class))).thenReturn(payout);
        when(payoutRepository.findById(PAYOUT_ID)).thenReturn(Optional.of(payout));
        when(payPalClient.createPayout(anyString(), eq(MANAGER_EMAIL), eq(new BigDecimal("90.00")),
                eq("USD"), eq(PAYOUT_ID.toString())))
                .thenReturn(new PayPalCreatePayoutResponse(
                        new PayPalCreatePayoutResponse.BatchHeader("paypal-batch-1", "PENDING")));
        when(payoutRepository.findByStatus(PayoutStatus.PROCESSING)).thenReturn(List.of(payout));
        when(earningRepository.findByPayoutId(PAYOUT_ID.toString())).thenReturn(List.of(earning));
        when(payPalClient.getPayoutBatch("paypal-batch-1"))
                .thenReturn(new PayPalPayoutDetailsResponse(
                        new PayPalPayoutDetailsResponse.BatchHeader("paypal-batch-1", "SUCCESS"), List.of()));

        service.runPayouts();

        assertThat(earning.getStatus()).isEqualTo(EarningStatus.PROCESSING);
        assertThat(payout.getStatus()).isEqualTo(PayoutStatus.PROCESSING);

        service.reconcilePayouts();

        assertThat(earning.getStatus()).isEqualTo(EarningStatus.PAID);
        assertThat(payout.getStatus()).isEqualTo(PayoutStatus.PAID);
        assertThat(payout.getPaypalEmail()).isEqualTo(MANAGER_EMAIL);
        assertThat(payout.getAmount()).isEqualByComparingTo("90.00");
        verify(payPalClient).createPayout(anyString(), eq(MANAGER_EMAIL), eq(new BigDecimal("90.00")),
                eq("USD"), eq(PAYOUT_ID.toString()));
    }

    @Test
    void doesNotStartPayoutForTravelEndingToday() {
        when(earningRepository.findByStatusAndTravelEndDateBefore(EarningStatus.PENDING, TODAY))
                .thenReturn(List.of());

        service.runPayouts();

        verify(earningRepository).findByStatusAndTravelEndDateBefore(EarningStatus.PENDING, TODAY);
        verifyNoInteractions(userClient, payPalClient, payoutRepository);
    }

        @Test
        void skipsManagersWithoutPaypalEmail() {
        ManagerEarning earning = earning(TODAY.minusDays(1));
        when(earningRepository.findByStatusAndTravelEndDateBefore(EarningStatus.PENDING, TODAY))
            .thenReturn(List.of(earning));
        when(userClient.getPaypalEmail(MANAGER_ID)).thenReturn(Optional.empty());

        service.runPayouts();

        verifyNoInteractions(payPalClient, payoutRepository);
        }

        @Test
        void releasesEarningsAfterPaypalRejectsPayout() {
        runTransactionCallbacks();
        ManagerEarning earning = earning(TODAY.minusDays(1));
        ManagerPayout payout = ManagerPayout.create(
            MANAGER_ID, MANAGER_EMAIL, new BigDecimal("90.00"), "USD");
        ReflectionTestUtils.setField(payout, "id", PAYOUT_ID);
        when(earningRepository.findByStatusAndTravelEndDateBefore(EarningStatus.PENDING, TODAY))
            .thenReturn(List.of(earning));
        when(userClient.getPaypalEmail(MANAGER_ID)).thenReturn(Optional.of(MANAGER_EMAIL));
        when(earningRepository.findAllById(List.of(EARNING_ID))).thenReturn(List.of(earning));
        when(payoutRepository.saveAndFlush(any(ManagerPayout.class))).thenReturn(payout);
        when(payoutRepository.findById(PAYOUT_ID)).thenReturn(Optional.of(payout));
        when(earningRepository.findByPayoutId(PAYOUT_ID.toString())).thenReturn(List.of(earning));
        when(payPalClient.createPayout(anyString(), eq(MANAGER_EMAIL), eq(new BigDecimal("90.00")),
            eq("USD"), eq(PAYOUT_ID.toString())))
            .thenThrow(HttpClientErrorException.create(HttpStatus.BAD_REQUEST, "Bad Request",
                HttpHeaders.EMPTY, new byte[0], StandardCharsets.UTF_8));

        service.runPayouts();

        assertThat(payout.getStatus()).isEqualTo(PayoutStatus.FAILED);
        assertThat(earning.getStatus()).isEqualTo(EarningStatus.PENDING);
        }

        @Test
        void retriesStaleSubmissionAndReleasesEarningsForFailedBatch() {
        runTransactionCallbacks();
            ReflectionTestUtils.setField(service, "maxAttempts", 10);
        ManagerPayout sending = ManagerPayout.create(
            MANAGER_ID, MANAGER_EMAIL, new BigDecimal("90.00"), "USD");
        ReflectionTestUtils.setField(sending, "id", PAYOUT_ID);
        ManagerPayout processing = ManagerPayout.create(
            MANAGER_ID, MANAGER_EMAIL, new BigDecimal("90.00"), "USD");
        UUID processingId = UUID.randomUUID();
        ReflectionTestUtils.setField(processing, "id", processingId);
        processing.markSubmitted("paypal-batch-failed");
        ManagerEarning earning = earning(TODAY.minusDays(1));
        earning.markProcessing(processingId.toString());

        when(payoutRepository.findByStatusAndUpdatedAtBefore(PayoutStatus.SENDING,
            Instant.parse("2026-12-24T11:58:00Z"))).thenReturn(List.of(sending));
        when(payoutRepository.findByStatus(PayoutStatus.PROCESSING)).thenReturn(List.of(processing));
        when(payoutRepository.findById(PAYOUT_ID)).thenReturn(Optional.of(sending));
        when(payoutRepository.findById(processingId)).thenReturn(Optional.of(processing));
        when(earningRepository.findByPayoutId(processingId.toString())).thenReturn(List.of(earning));
        when(payPalClient.createPayout(anyString(), eq(MANAGER_EMAIL), eq(new BigDecimal("90.00")),
            eq("USD"), eq(PAYOUT_ID.toString())))
            .thenThrow(HttpServerErrorException.create(HttpStatus.BAD_GATEWAY, "Bad Gateway",
                HttpHeaders.EMPTY, new byte[0], StandardCharsets.UTF_8));
        when(payPalClient.getPayoutBatch("paypal-batch-failed"))
            .thenReturn(new PayPalPayoutDetailsResponse(
                new PayPalPayoutDetailsResponse.BatchHeader("paypal-batch-failed", "FAILED"), List.of()));

        service.reconcilePayouts();

        assertThat(sending.getAttempts()).isEqualTo(1);
        assertThat(sending.getStatus()).isEqualTo(PayoutStatus.SENDING);
        assertThat(processing.getStatus()).isEqualTo(PayoutStatus.FAILED);
        assertThat(earning.getStatus()).isEqualTo(EarningStatus.PENDING);
        }

    private ManagerEarning earning(LocalDate travelEndDate) {
        Payment payment = Payment.create(
                UUID.randomUUID(), UUID.randomUUID(), "traveler-456",
                PaymentProvider.PAYPAL, PaymentMethod.PAYPAL,
                new BigDecimal("100.00"), "USD");
        payment.setId(UUID.randomUUID());
        payment.setManagerId(MANAGER_ID);
        payment.setTravelEndDate(travelEndDate);

        ManagerEarning earning = ManagerEarning.from(payment, new BigDecimal("0.10"));
        ReflectionTestUtils.setField(earning, "id", EARNING_ID);
        return earning;
    }
}