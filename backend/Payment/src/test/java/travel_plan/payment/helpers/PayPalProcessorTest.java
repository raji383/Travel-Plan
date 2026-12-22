package travel_plan.payment.helpers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import travel_plan.payment.config.PayPalClient;
import travel_plan.payment.dto.paypal.OrderCommand;
import travel_plan.payment.dto.paypal.PayPalCaptureResponse;
import travel_plan.payment.dto.paypal.PayPalCreateOrderResponse;
import travel_plan.payment.dto.paypal.PayPalRefundResponse;
import travel_plan.payment.dto.paypal.CaptureStatus;
import travel_plan.payment.model.enums.PaymentProvider;

@ExtendWith(MockitoExtension.class)
class PayPalProcessorTest {

    @Mock
    private PayPalClient client;

    @Test
    void createsOrdersAndMapsCompletedCaptureAndRefund() {
        PayPalProcessor processor = new PayPalProcessor(client);
        var command = new OrderCommand(java.util.UUID.randomUUID(), new BigDecimal("10.00"),
                "USD", "subscription", "idempotency-key");
        when(client.createOrder(command.amount(), command.currency(), command.paymentId().toString(),
                command.description(), command.idempotencyKey()))
                .thenReturn(new PayPalCreateOrderResponse("order-1", "CREATED", List.of()));
        when(client.captureOrder("order-1", command.idempotencyKey())).thenReturn(capture("COMPLETED"));
        when(client.refundCapture("capture-1", new BigDecimal("10.00"), "USD", "refund-key"))
                .thenReturn(new PayPalRefundResponse("refund-1", "COMPLETED"));

        assertThat(processor.provider()).isEqualTo(PaymentProvider.PAYPAL);
        assertThat(processor.createOrder(command).orderId()).isEqualTo("order-1");
        var result = processor.capture("order-1", command.idempotencyKey());
        var refund = processor.refund("capture-1", new BigDecimal("10.00"), "USD", "refund-key");

        assertThat(result.status()).isEqualTo(CaptureStatus.COMPLETED);
        assertThat(result.captureId()).isEqualTo("capture-1");
        assertThat(result.amount()).isEqualByComparingTo("10.00");
        assertThat(refund.accepted()).isTrue();
        assertThat(refund.refundId()).isEqualTo("refund-1");
    }

    @Test
    void mapsPendingAndInvalidCaptureResponsesWithoutTreatingThemAsPaid() {
        PayPalProcessor processor = new PayPalProcessor(client);
        when(client.captureOrder("order-pending", "key")).thenReturn(capture("PENDING"));
        when(client.captureOrder("order-empty", "key"))
                .thenReturn(new PayPalCaptureResponse("order-empty", "COMPLETED", List.of()));

        assertThat(processor.capture("order-pending", "key").status()).isEqualTo(CaptureStatus.PENDING);
        assertThat(processor.capture("order-empty", "key").status()).isEqualTo(CaptureStatus.FAILED);
    }

    private static PayPalCaptureResponse capture(String status) {
        var amount = new PayPalCaptureResponse.Money("USD", "10.00");
        var capture = new PayPalCaptureResponse.Capture("capture-1", status, amount);
        var payments = new PayPalCaptureResponse.Payments(List.of(capture));
        return new PayPalCaptureResponse("order-1", "COMPLETED",
                List.of(new PayPalCaptureResponse.PurchaseUnit(payments)));
    }
}
