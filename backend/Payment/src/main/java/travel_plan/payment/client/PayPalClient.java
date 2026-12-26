package travel_plan.payment.client;

import travel_plan.payment.config.PayPalProperties;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;

import travel_plan.payment.dto.paypal.PayPalCaptureResponse;
import travel_plan.payment.dto.paypal.PayPalCreateOrderResponse;
import travel_plan.payment.dto.paypal.PayPalCreatePayoutResponse;
import travel_plan.payment.dto.paypal.PayPalPayoutDetailsResponse;
import travel_plan.payment.dto.paypal.PayPalRefundResponse;
import travel_plan.payment.dto.paypal.PayPalTokenResponse;
import travel_plan.payment.model.enums.PaymentMethod;

@Component
public class PayPalClient {

    private final RestClient restClient;
    private final PayPalProperties properties;

    private volatile String cachedToken;
    private volatile Instant tokenExpiresAt = Instant.EPOCH;

    public PayPalClient(RestClient paypalRestClient, PayPalProperties properties) {
        this.restClient = paypalRestClient;
        this.properties = properties;
    }

    public String getAccessToken() {
        if (cachedToken != null && Instant.now().isBefore(tokenExpiresAt))
            return cachedToken;
        synchronized (this) {
            if (cachedToken != null && Instant.now().isBefore(tokenExpiresAt))
                return cachedToken;

            MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
            form.add("grant_type", "client_credentials");

            PayPalTokenResponse res = restClient.post()
                    .uri("/v1/oauth2/token")
                    .headers(h -> h.setBasicAuth(properties.clientId(), properties.clientSecret()))
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body(form)
                    .retrieve()
                    .body(PayPalTokenResponse.class);

            if (res == null || res.accessToken() == null || res.accessToken().isBlank()
                    || res.expiresIn() == null || res.expiresIn() <= 0) {
                throw new IllegalStateException("PayPal authentication returned an invalid token response");
            }
            cachedToken = res.accessToken();
            tokenExpiresAt = Instant.now().plusSeconds(Math.max(1, res.expiresIn() - 120));
            return cachedToken;
        }
    }

    public PayPalCreateOrderResponse createOrder(BigDecimal amount, String currency,
            String reference, String description, String requestId,
            PaymentMethod method, String returnUrl, String cancelUrl) {
        Objects.requireNonNull(method, "Payment method is required");

        Map<String, Object> experienceContext = Map.of(
                "user_action", "PAY_NOW",
                "shipping_preference", "NO_SHIPPING",
                "landing_page", landingPageFor(method),
                "return_url", returnUrl,
                "cancel_url", cancelUrl);
        Map<String, Object> body = Map.of(
                "intent", "CAPTURE",
                "purchase_units", List.of(Map.of(
                        "reference_id", reference,
                        "custom_id", reference,
                        "description", description,
                        "amount", Map.of("currency_code", currency, "value", format(amount)))),
                "payment_source", Map.of("paypal", Map.of("experience_context", experienceContext)));

        PayPalCreateOrderResponse response = restClient.post()
                .uri("/v2/checkout/orders")
                .headers(h -> {
                    h.setBearerAuth(getAccessToken());
                    h.set("PayPal-Request-Id", requestId);
                })
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .retrieve()
                .body(PayPalCreateOrderResponse.class);
        if (response == null || response.id() == null || response.id().isBlank()) {
            throw new IllegalStateException("PayPal returned an invalid order response");
        }
        return response;
    }

    private static String landingPageFor(PaymentMethod method) {
        // Orders v2 uses BILLING for guest/card checkout. GUEST_CHECKOUT is not
        // a valid value for payment_source.paypal.experience_context.
        return switch (method) {
            case PAYPAL -> "LOGIN";
            case CARD -> "BILLING";
        };
    }

    public PayPalCaptureResponse captureOrder(String orderId, String requestId) {
        return restClient.post()
                .uri("/v2/checkout/orders/{orderId}/capture", orderId)
                .headers(h -> {
                    h.setBearerAuth(getAccessToken());
                    h.set("PayPal-Request-Id", requestId);
                })
                .contentType(MediaType.APPLICATION_JSON)
                .retrieve()
                .body(PayPalCaptureResponse.class);
    }

    public PayPalCaptureResponse getOrder(String orderId) {
        return restClient.get()
                .uri("/v2/checkout/orders/{id}", orderId)
                .headers(h -> h.setBearerAuth(getAccessToken()))
                .retrieve()
                .body(PayPalCaptureResponse.class);
    }

    public PayPalRefundResponse refundCapture(String captureId, BigDecimal amount,
            String currency, String requestId) {
        Map<String, Object> body = Map.of("amount",
                Map.of("currency_code", currency, "value", format(amount)));

        return restClient.post()
                .uri("/v2/payments/captures/{id}/refund", captureId)
                .headers(h -> {
                    h.setBearerAuth(getAccessToken());
                    h.set("PayPal-Request-Id", requestId);
                })
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .retrieve()
                .body(PayPalRefundResponse.class);
    }

    private static String format(BigDecimal amount) {
        return amount.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    public PayPalCreatePayoutResponse createPayout(
            String senderBatchId, String recipientEmail,
            BigDecimal amount, String currency, String senderItemId) {
        Map<String, Object> body = Map.of(
                "sender_batch_header", Map.of(
                        "sender_batch_id", senderBatchId,
                        "recipient_type", "EMAIL",
                        "email_subject", "Your Travel Plan payout"),
                "items", List.of(Map.of(
                        "receiver", recipientEmail,
                        "sender_item_id", senderItemId,
                        "note", "Earnings payout for completed travels",
                        "amount", Map.of("currency", currency, "value", format(amount)))));

        PayPalCreatePayoutResponse response = restClient.post()
                .uri("/v1/payments/payouts")
                .headers(h -> {
                    h.setBearerAuth(getAccessToken());
                    h.set("PayPal-Request-Id", senderBatchId);
                })
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .retrieve()
                .body(PayPalCreatePayoutResponse.class);
        if (response == null || response.batchHeader() == null
                || response.batchHeader().payoutBatchId() == null
                || response.batchHeader().payoutBatchId().isBlank()) {
            throw new IllegalStateException("PayPal returned an invalid payout response");
        }
        return response;
    }

    public PayPalPayoutDetailsResponse getPayoutBatch(String payoutBatchId) {
        return restClient.get()
                .uri("/v1/payments/payouts/{id}", payoutBatchId)
                .headers(h -> h.setBearerAuth(getAccessToken()))
                .retrieve()
                .body(PayPalPayoutDetailsResponse.class);
    }

  
}
