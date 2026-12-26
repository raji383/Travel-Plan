package travel_plan.payment.helpers;

import java.math.BigDecimal;

import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClientResponseException;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import travel_plan.payment.client.PayPalClient;
import travel_plan.payment.config.PayPalProperties;
import travel_plan.payment.config.PaymentProperties;
import travel_plan.payment.dto.paypal.CaptureResult;
import travel_plan.payment.dto.paypal.CaptureStatus;
import travel_plan.payment.dto.paypal.OrderCommand;
import travel_plan.payment.dto.paypal.PayPalCaptureResponse;
import travel_plan.payment.dto.paypal.ProviderOrder;
import travel_plan.payment.dto.paypal.RefundResult;
import travel_plan.payment.model.enums.PaymentProvider;

@Component
@RequiredArgsConstructor
@Slf4j
public class PayPalProcessor implements PaymentProcessor {

    private final PayPalClient client;
    private final PayPalProperties payPalProperties;
    private final PaymentProperties paymentProperties;


    
    @Override
    public PaymentProvider provider() {
        return PaymentProvider.PAYPAL;
    }

    @Override
    public ProviderOrder createOrder(OrderCommand command) {
        String front = paymentProperties.frontendBaseUrl();
        String returnUrl = front + "/checkout/return?paymentId=" + command.paymentId()
                + "&travelId=" + command.travelId();
        String cancelUrl = front + "/checkout/cancel?paymentId=" + command.paymentId()
                + "&travelId=" + command.travelId();
        var order = client.createOrder(command.amount(), command.currency(), command.paymentId().toString(),
                command.description(), command.idempotencyKey(), command.method(), returnUrl, cancelUrl);
        return new ProviderOrder(order.id());
    }

    @Override
    public String approvalUrl(String orderId) {
        return payPalProperties.checkoutUrl() + "?token=" + orderId; 
    }

    @Override
    public CaptureResult capture(String orderId, String idempotencyKey) {
        try {
            return toResult(client.captureOrder(orderId, idempotencyKey));
        } catch (RestClientResponseException e) {
            if (e.getStatusCode().value() == 422) {
                String body = e.getResponseBodyAsString();
                log.warn("PayPal rejected capture of {}: {}", orderId, body);
                if (body.contains("ORDER_NOT_APPROVED")) {
                    return CaptureResult.notApproved();
                }
                if (body.contains("ORDER_ALREADY_CAPTURED")) {
                    log.warn("Order {} was already captured; retrieving its PayPal details", orderId);
                    return toResult(client.getOrder(orderId));
                }
                return CaptureResult.failed("Payment declined by PayPal");
            }
            throw e;
        }
    }

    private CaptureResult toResult(PayPalCaptureResponse response) {
        var capture = firstCapture(response);
        if (capture == null) {
            return CaptureResult.failed("PayPal returned no capture");
        }
        return switch (capture.status()) {
            case "COMPLETED" -> new CaptureResult(CaptureStatus.COMPLETED, capture.id(),
                    new BigDecimal(capture.amount().value()), capture.amount().currencyCode(), null);
            case "PENDING" -> CaptureResult.pending();
            default -> CaptureResult.failed("Capture " + capture.status());
        };
    }

    @Override
    public RefundResult refund(String captureId, BigDecimal amount, String currency, String key) {
        try {
            var res = client.refundCapture(captureId, amount, currency, key);
            if (res == null) return new RefundResult(false, null, "PayPal returned no refund response");
            boolean ok = "COMPLETED".equals(res.status()) || "PENDING".equals(res.status());
            return new RefundResult(ok, res.id(), ok ? null : "Refund " + res.status());
        } catch (RestClientResponseException e) {
            if (e.getStatusCode().is4xxClientError()) {
                String body = e.getResponseBodyAsString();
                if (body.contains("CAPTURE_FULLY_REFUNDED")) {
                    log.info("Capture {} is already fully refunded in PayPal", captureId);
                    return new RefundResult(true, null, null);
                }
                log.warn("PayPal rejected refund for capture {}: {}", captureId, body);
                return new RefundResult(false, null, "PayPal rejected the refund");
            }
            throw e;
        }
    }

    private PayPalCaptureResponse.Capture firstCapture(PayPalCaptureResponse res) {
        if (res == null || res.purchaseUnits() == null || res.purchaseUnits().isEmpty())
            return null;
        var payments = res.purchaseUnits().get(0).payments();
        if (payments == null || payments.captures() == null || payments.captures().isEmpty())
            return null;
        return payments.captures().get(0);
    }
}
