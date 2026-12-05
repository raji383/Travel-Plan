package travel_plan.payment.dto.response;

import java.time.LocalDateTime;
import java.util.UUID;

import travel_plan.payment.model.enums.PaymentEnvironment;
import travel_plan.payment.model.enums.PaymentProvider;

public record PaymentGatewayResponse(
        UUID id,
        PaymentProvider provider,
        String displayName,
        PaymentEnvironment environment,
        boolean enabled,
        LocalDateTime createdAt,
        LocalDateTime updatedAt) {
}