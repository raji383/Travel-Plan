package travel_plan.payment.helpers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.web.client.HttpClientErrorException;

import travel_plan.payment.client.PayPalClient;
import travel_plan.payment.config.PayPalProperties;
import travel_plan.payment.config.PaymentProperties;
import travel_plan.payment.model.enums.PaymentEnvironment;
import travel_plan.payment.dto.paypal.OrderCommand;
import travel_plan.payment.dto.paypal.PayPalCaptureResponse;
import travel_plan.payment.dto.paypal.PayPalCreateOrderResponse;
import travel_plan.payment.dto.paypal.PayPalRefundResponse;
import travel_plan.payment.dto.paypal.CaptureStatus;
import travel_plan.payment.model.enums.PaymentProvider;
import travel_plan.payment.model.enums.PaymentMethod;

@ExtendWith(MockitoExtension.class)
class PayPalProcessorTest {

    @Mock
    private PayPalClient client;

    @Test
    void createsOrdersAndMapsCompletedCaptureAndRefund() {
        PayPalProcessor processor = new PayPalProcessor(client,
                new PayPalProperties("https://paypal.test", "client", "secret", "https://paypal.test/checkoutnow"),
                new PaymentProperties(PaymentEnvironment.SANDBOX, "USD", java.util.Map.of(), "token", 10,
                        "https://travel.test"));
        var command = new OrderCommand(java.util.UUID.randomUUID(), java.util.UUID.randomUUID(), new BigDecimal("10.00"),
                "USD", "subscription", "idempotency-key", PaymentMethod.CARD);
        when(client.createOrder(command.amount(), command.currency(), command.paymentId().toString(),
                command.description(), command.idempotencyKey(), command.method(),
                "https://travel.test/checkout/return?paymentId=" + command.paymentId() + "&travelId=" + command.travelId(),
                "https://travel.test/checkout/cancel?paymentId=" + command.paymentId() + "&travelId=" + command.travelId()))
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
        PayPalProcessor processor = new PayPalProcessor(client,
                new PayPalProperties("https://paypal.test", "client", "secret", "https://paypal.test/checkoutnow"),
                new PaymentProperties(PaymentEnvironment.SANDBOX, "USD", java.util.Map.of(), "token", 10,
                        "https://travel.test"));
        when(client.captureOrder("order-pending", "key")).thenReturn(capture("PENDING"));
        when(client.captureOrder("order-empty", "key"))
                .thenReturn(new PayPalCaptureResponse("order-empty", "COMPLETED", List.of()));

        assertThat(processor.capture("order-pending", "key").status()).isEqualTo(CaptureStatus.PENDING);
        assertThat(processor.capture("order-empty", "key").status()).isEqualTo(CaptureStatus.FAILED);
    }

    @Test
        void retrievesCaptureForAlreadyCapturedOrder() {
        PayPalProcessor processor = new PayPalProcessor(client,
                new PayPalProperties("https://paypal.test", "client", "secret", "https://paypal.test/checkoutnow"),
                new PaymentProperties(PaymentEnvironment.SANDBOX, "USD", java.util.Map.of(), "token", 10,
                        "https://travel.test"));
        when(client.captureOrder("order-captured", "key"))
                .thenThrow(paypalError("ORDER_ALREADY_CAPTURED"));
                when(client.getOrder("order-captured")).thenReturn(capture("COMPLETED"));

                var result = processor.capture("order-captured", "key");

                assertThat(result.status()).isEqualTo(CaptureStatus.COMPLETED);
                assertThat(result.captureId()).isEqualTo("capture-1");
                assertThat(result.amount()).isEqualByComparingTo("10.00");
    }

    @Test
    void treatsAlreadyFullyRefundedCaptureAsRefunded() {
        PayPalProcessor processor = new PayPalProcessor(client,
                new PayPalProperties("https://paypal.test", "client", "secret", "https://paypal.test/checkoutnow"),
                new PaymentProperties(PaymentEnvironment.SANDBOX, "USD", java.util.Map.of(), "token", 10,
                        "https://travel.test"));
        when(client.refundCapture("capture-fully-refunded", new BigDecimal("10.00"), "USD", "refund-key"))
                .thenThrow(paypalError("CAPTURE_FULLY_REFUNDED"));

        var result = processor.refund("capture-fully-refunded", new BigDecimal("10.00"), "USD", "refund-key");

        assertThat(result.accepted()).isTrue();
        assertThat(result.refundId()).isNull();
    }

    private static HttpClientErrorException paypalError(String issue) {
        return HttpClientErrorException.create(HttpStatus.UNPROCESSABLE_ENTITY, "Unprocessable Entity",
                HttpHeaders.EMPTY, ("{\"name\":\"UNPROCESSABLE_ENTITY\",\"details\":[{\"issue\":\""
                        + issue + "\"}]}").getBytes(StandardCharsets.UTF_8), StandardCharsets.UTF_8);
    }

    private static PayPalCaptureResponse capture(String status) {
        var amount = new PayPalCaptureResponse.Money("USD", "10.00");
        var capture = new PayPalCaptureResponse.Capture("capture-1", status, amount);
        var payments = new PayPalCaptureResponse.Payments(List.of(capture));
        return new PayPalCaptureResponse("order-1", "COMPLETED",
                List.of(new PayPalCaptureResponse.PurchaseUnit(payments)));
    }
}
