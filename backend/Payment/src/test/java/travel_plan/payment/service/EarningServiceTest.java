package travel_plan.payment.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.test.util.ReflectionTestUtils;

import travel_plan.payment.model.ManagerEarning;
import travel_plan.payment.model.Payment;
import travel_plan.payment.model.enums.EarningStatus;
import travel_plan.payment.model.enums.PaymentMethod;
import travel_plan.payment.model.enums.PaymentProvider;
import travel_plan.payment.model.enums.PaymentStatus;
import travel_plan.payment.repository.ManagerEarningRepository;

@ExtendWith(MockitoExtension.class)
class EarningServiceTest {

    private static final UUID PAYMENT_ID = UUID.randomUUID();

    @Mock
    private ManagerEarningRepository repository;

    private EarningService service;

    @BeforeEach
    void setUp() {
        service = new EarningService(repository);
        ReflectionTestUtils.setField(service, "commissionRate", new BigDecimal("0.10"));
    }

    @Test
    void recordsNetManagerEarningForSuccessfulPayment() {
        Payment payment = payment(PaymentStatus.SUCCEEDED);
        when(repository.findByPaymentId(PAYMENT_ID)).thenReturn(Optional.empty());

        service.record(payment);

        var captor = org.mockito.ArgumentCaptor.forClass(ManagerEarning.class);
        verify(repository).save(captor.capture());
        assertThat(captor.getValue().getGrossAmount()).isEqualByComparingTo("100.00");
        assertThat(captor.getValue().getCommission()).isEqualByComparingTo("10.00");
        assertThat(captor.getValue().getNetAmount()).isEqualByComparingTo("90.00");
        assertThat(captor.getValue().getStatus()).isEqualTo(EarningStatus.PENDING);
    }

    @Test
    void skipsUnsuccessfulUnassignedAndDuplicatePayments() {
        service.record(payment(PaymentStatus.CREATED));

        Payment unassigned = payment(PaymentStatus.SUCCEEDED);
        unassigned.setManagerId(null);
        service.record(unassigned);

        when(repository.findByPaymentId(PAYMENT_ID)).thenReturn(Optional.of(mock(ManagerEarning.class)));
        service.record(payment(PaymentStatus.SUCCEEDED));

        verify(repository, never()).save(org.mockito.ArgumentMatchers.any(ManagerEarning.class));
    }

    @Test
    void reversesPendingEarningAndLeavesProcessingEarningUnchanged() {
        ManagerEarning pending = earning();
        when(repository.findByPaymentId(PAYMENT_ID)).thenReturn(Optional.of(pending));

        service.reverse(PAYMENT_ID);

        assertThat(pending.getStatus()).isEqualTo(EarningStatus.REVERSED);

        ManagerEarning processing = mock(ManagerEarning.class);
        when(processing.getStatus()).thenReturn(EarningStatus.PROCESSING);
        when(repository.findByPaymentId(PAYMENT_ID)).thenReturn(Optional.of(processing));

        service.reverse(PAYMENT_ID);

        verify(processing, never()).reverse();

        ManagerEarning reversed = mock(ManagerEarning.class);
        when(reversed.getStatus()).thenReturn(EarningStatus.REVERSED);
        when(repository.findByPaymentId(PAYMENT_ID)).thenReturn(Optional.of(reversed));

        service.reverse(PAYMENT_ID);

        verify(reversed, never()).reverse();
    }

    private static Payment payment(PaymentStatus status) {
        Payment payment = Payment.create(UUID.randomUUID(), UUID.randomUUID(), "traveler-1",
                PaymentProvider.PAYPAL, PaymentMethod.PAYPAL, new BigDecimal("100.00"), "USD");
        payment.setId(PAYMENT_ID);
        payment.setManagerId("manager-1");
        payment.setTravelEndDate(LocalDate.of(2027, 1, 1));
        payment.setStatus(status);
        return payment;
    }

    private static ManagerEarning earning() {
        return ManagerEarning.from(payment(PaymentStatus.SUCCEEDED), new BigDecimal("0.10"));
    }
}