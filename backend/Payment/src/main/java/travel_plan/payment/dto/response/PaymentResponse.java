package travel_plan.payment.dto.response;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import travel_plan.payment.model.Payment;
import travel_plan.payment.model.enums.PaymentMethod;
import travel_plan.payment.model.enums.PaymentProvider;
import travel_plan.payment.model.enums.PaymentStatus;

public record PaymentResponse(UUID id, UUID subscriptionId, PaymentProvider provider,
        PaymentMethod method, PaymentStatus status,
        BigDecimal amount, String currency,
        BigDecimal originalAmount, String originalCurrency,
        String providerOrderId, String failureReason,
        Instant createdAt, Instant completedAt, String approveUrl) {
    public static PaymentResponse from(Payment p) {
        return new PaymentResponse(p.getId(), p.getSubscriptionId(), p.getProvider(), p.getMethod(),
                p.getStatus(), p.getAmount(), p.getCurrency(), p.getOriginalAmount(),
                p.getOriginalCurrency(), p.getProviderOrderId(), p.getFailureReason(),
                p.getCreatedAt(), p.getCompletedAt(), null);
    }

    public PaymentResponse withApproveUrl(String url) {
        return new PaymentResponse(id, subscriptionId, provider, method, status, amount, currency,
                originalAmount, originalCurrency, providerOrderId, failureReason,
                createdAt, completedAt, url);
    }
}