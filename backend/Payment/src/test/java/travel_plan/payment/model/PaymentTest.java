package travel_plan.payment.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import travel_plan.payment.exception.ApiException;
import travel_plan.payment.model.enums.PaymentMethod;
import travel_plan.payment.model.enums.PaymentProvider;
import travel_plan.payment.model.enums.PaymentStatus;

class PaymentTest {

    @Test
    void appliesCaptureRefundAndNotificationTransitions() {
        Payment payment = payment();
        Instant now = Instant.parse("2026-01-01T10:00:00Z");

        payment.markProcessing();
        assertThat(payment.markSucceeded("capture-1", now)).isTrue();
        assertThat(payment.markSucceeded("capture-1", now)).isFalse();
        payment.recordNotifyFailure();
        payment.markTravelNotified(now);
        payment.startRefund();
        payment.markRefundFailed("provider unavailable");
        payment.startRefund();
        payment.markRefunded("refund-1", now);

        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.REFUNDED);
        assertThat(payment.getNotifyAttempts()).isEqualTo(1);
        assertThat(payment.getTravelNotifiedAt()).isEqualTo(now);
        assertThat(payment.getProviderRefundId()).isEqualTo("refund-1");
        assertThat(payment.getRefundedAt()).isEqualTo(now);
    }

    @Test
    void boundsFailureReasonsAndCancelsUnpaidPayments() {
        Payment failed = payment();
        failed.markFailed("x".repeat(300));
        assertThat(failed.getFailureReason()).hasSize(255);

        Payment cancelled = payment();
        cancelled.cancel();
        assertThat(cancelled.getStatus()).isEqualTo(PaymentStatus.CANCELLED);
        assertThat(cancelled.isOwnedBy("traveler-1")).isTrue();
        assertThat(cancelled.isOwnedBy("traveler-2")).isFalse();
    }

    @Test
    void cannotCancelPaymentWhileCaptureIsProcessing() {
        Payment payment = payment();
        payment.markProcessing();

        assertThatThrownBy(payment::cancel)
                .isInstanceOf(ApiException.class)
                .hasMessage("Cannot cancel a payment that is PROCESSING");
        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.PROCESSING);
    }

    @Test
    void rejectsInvalidStateTransitions() {
        Payment payment = payment();
        payment.markFailed("declined");

        assertThatThrownBy(payment::startRefund).isInstanceOf(ApiException.class);
        assertThatThrownBy(() -> payment.markSucceeded("capture-1", Instant.now()))
                .isInstanceOf(ApiException.class);
    }

    @Test
    void returnsProcessingPaymentToCreatedAndAllowsNullFailureReason() {
        Payment payment = payment();
        payment.markProcessing();
        payment.backToCreated();
        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.CREATED);

        payment.markFailed(null);
        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.FAILED);
        assertThat(payment.getFailureReason()).isNull();
    }

    private static Payment payment() {
        return Payment.create(UUID.randomUUID(), UUID.randomUUID(), "traveler-1",
                PaymentProvider.PAYPAL, PaymentMethod.PAYPAL, new BigDecimal("10.00"), "USD");
    }
}
