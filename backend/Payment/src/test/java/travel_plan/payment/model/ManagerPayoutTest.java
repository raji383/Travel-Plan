package travel_plan.payment.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.Instant;

import org.junit.jupiter.api.Test;

import travel_plan.payment.model.enums.PayoutStatus;

class ManagerPayoutTest {

    @Test
    void recordsSubmissionFailuresAndTerminalPayoutStates() {
        ManagerPayout payout = ManagerPayout.create("manager-1", "manager@example.test",
                new BigDecimal("90.00"), "USD");

        payout.recordAttemptFailure("x".repeat(300));
        assertThat(payout.getAttempts()).isEqualTo(1);
        assertThat(payout.getFailureReason()).hasSize(255);
        payout.markSubmitted("batch-1");
        assertThat(payout.getStatus()).isEqualTo(PayoutStatus.PROCESSING);
        assertThat(payout.getFailureReason()).isNull();
        payout.markPaid(Instant.parse("2026-12-26T12:00:00Z"));
        assertThat(payout.getStatus()).isEqualTo(PayoutStatus.PAID);
        assertThat(payout.getPaidAt()).isEqualTo(Instant.parse("2026-12-26T12:00:00Z"));

        payout.markFailed(null);
        assertThat(payout.getStatus()).isEqualTo(PayoutStatus.FAILED);
        assertThat(payout.getFailureReason()).isNull();
    }
}