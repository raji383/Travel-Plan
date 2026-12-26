package travel_plan.payment.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import travel_plan.payment.model.enums.EarningStatus;
import travel_plan.payment.model.enums.PaymentMethod;
import travel_plan.payment.model.enums.PaymentProvider;

class ManagerEarningTest {

    @Test
    void calculatesAndTransitionsEarningThroughPayoutLifecycle() {
        Payment payment = Payment.create(UUID.randomUUID(), UUID.randomUUID(), "traveler-1",
                PaymentProvider.PAYPAL, PaymentMethod.PAYPAL, new BigDecimal("10.00"), "USD");
        payment.setId(UUID.randomUUID());
        payment.setManagerId("manager-1");

        ManagerEarning earning = ManagerEarning.from(payment, new BigDecimal("0.125"));

        assertThat(earning.getCommission()).isEqualByComparingTo("1.25");
        assertThat(earning.getNetAmount()).isEqualByComparingTo("8.75");
        assertThat(earning.getStatus()).isEqualTo(EarningStatus.PENDING);
        earning.markProcessing("payout-1");
        earning.releaseToPending();
        assertThat(earning.getStatus()).isEqualTo(EarningStatus.PENDING);
        earning.markProcessing("payout-2");
        earning.markPaid();
        earning.releaseToPending();
        assertThat(earning.getStatus()).isEqualTo(EarningStatus.PAID);
        assertThatThrownBy(() -> earning.markProcessing("payout-3"))
            .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(earning::markPaid).isInstanceOf(IllegalStateException.class);
    }
}