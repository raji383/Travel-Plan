package travel_plan.payment.controller;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.UUID;

import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import lombok.RequiredArgsConstructor;
import travel_plan.payment.config.PaymentProperties;
import travel_plan.payment.dto.feignclient.RefundOutcome;
import travel_plan.payment.dto.feignclient.ReleaseSubscriptionRequest;
import travel_plan.payment.dto.feignclient.ReleaseSubscriptionResponse;
import travel_plan.payment.exception.ApiException;
import travel_plan.payment.service.PaymentService;

@RestController
@RequestMapping("/internal/payments")
@RequiredArgsConstructor
public class InternalPaymentController {

    private final PaymentService paymentService;
    private final PaymentProperties props;

    @PostMapping("/subscriptions/{subscriptionId}/release")
    public ReleaseSubscriptionResponse release(
            @PathVariable UUID subscriptionId,
            @RequestHeader(name = "X-Internal-Token", required = false) String token,
            @RequestBody(required = false) ReleaseSubscriptionRequest request) {
        verifyInternalToken(token);
        String reason = (request == null || request.reason() == null || request.reason().isBlank())
                ? "SUBSCRIPTION_CANCELLED"
                : request.reason();
        RefundOutcome outcome = paymentService.releaseSubscription(subscriptionId, reason);
        return new ReleaseSubscriptionResponse(outcome);
    }

    private void verifyInternalToken(String provided) {
        String expected = props.internalToken();
        if (provided == null || expected == null || expected.isBlank()) {
            throw ApiException.unauthorized("Invalid internal token");
        }
        boolean match = MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.UTF_8),
                provided.getBytes(StandardCharsets.UTF_8));
        if (!match) {
            throw ApiException.forbidden("Invalid internal token");
        }
    }
}