package travel_plan.payment.helpers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;

import travel_plan.payment.dto.paypal.CaptureResult;
import travel_plan.payment.dto.paypal.OrderCommand;
import travel_plan.payment.dto.paypal.ProviderOrder;
import travel_plan.payment.dto.paypal.RefundResult;
import travel_plan.payment.model.enums.PaymentProvider;

class PaymentProcessorDefaultsTest {

    @Test
    void defaultApprovalUrlIsAbsentAndCancelIsSafeToIgnore() {
        PaymentProcessor processor = new PaymentProcessor() {
            @Override
            public PaymentProvider provider() {
                return PaymentProvider.PAYPAL;
            }

            @Override
            public ProviderOrder createOrder(OrderCommand command) {
                return new ProviderOrder("order-1");
            }

            @Override
            public CaptureResult capture(String providerOrderId, String idempotencyKey) {
                return CaptureResult.pending();
            }

            @Override
            public RefundResult refund(String captureId, BigDecimal amount, String currency, String idempotencyKey) {
                return new RefundResult(true, "refund-1", null);
            }
        };

        assertThat(processor.approvalUrl("order-1")).isNull();
        assertThatCode(() -> processor.cancel("order-1")).doesNotThrowAnyException();
    }
}