package travel_plan.payment.helpers;

import java.math.BigDecimal;

import travel_plan.payment.dto.paypal.CaptureResult;
import travel_plan.payment.dto.paypal.OrderCommand;
import travel_plan.payment.dto.paypal.ProviderOrder;
import travel_plan.payment.dto.paypal.RefundResult;
import travel_plan.payment.model.enums.PaymentProvider;

public interface PaymentProcessor {
    PaymentProvider provider();
    default String approvalUrl(String providerOrderId) { return null; }
    ProviderOrder createOrder(OrderCommand command);
    CaptureResult capture(String providerOrderId, String idempotencyKey);
    RefundResult refund(String captureId, BigDecimal amount, String currency, String idempotencyKey);
    default void cancel(String providerOrderId) { }   // PayPal orders just expire
}