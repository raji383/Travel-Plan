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
    public ProviderOrder createOrder(OrderCommand c) {
        String front = paymentProperties.frontendBaseUrl();
        String returnUrl = front + "/checkout/return?paymentId=" + c.paymentId();
        String cancelUrl = front + "/checkout/cancel?paymentId=" + c.paymentId();
        var res = client.createOrder(c.amount(), c.currency(), c.paymentId().toString(),
                c.description(), c.idempotencyKey(), returnUrl, cancelUrl);
        return new ProviderOrder(res.id());
    }

    @Override
    public String approvalUrl(String orderId) {
        return payPalProperties.checkoutUrl() + "?token=" + orderId; 
    }

    @Override
    public CaptureResult capture(String orderId, String idempotencyKey) {
        try {
            var res = client.captureOrder(orderId, idempotencyKey);
            var capture = firstCapture(res);
            if (capture == null) {
                return CaptureResult.failed("PayPal returned no capture");
            }
            return switch (capture.status()) {
                case "COMPLETED" -> new CaptureResult(CaptureStatus.COMPLETED, capture.id(),
                        new BigDecimal(capture.amount().value()), capture.amount().currencyCode(), null);
                case "PENDING" -> CaptureResult.pending();
                default -> CaptureResult.failed("Capture " + capture.status());
            };
        } catch (RestClientResponseException e) {
            if (e.getStatusCode().value() == 422) {
                String body = e.getResponseBodyAsString();
                log.warn("PayPal rejected capture of {}: {}", orderId, body);
                if (body.contains("ORDER_NOT_APPROVED")) {
                    return CaptureResult.notApproved();
                }
                return CaptureResult.failed("Payment declined by PayPal");
            }
            throw e;
        }
    }

    @Override
    public RefundResult refund(String captureId, BigDecimal amount, String currency, String key) {
        try {
            var res = client.refundCapture(captureId, amount, currency, key);
            boolean ok = "COMPLETED".equals(res.status()) || "PENDING".equals(res.status());
            return new RefundResult(ok, res.id(), ok ? null : "Refund " + res.status());
        } catch (RestClientResponseException e) {
            if (e.getStatusCode().is4xxClientError()) {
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