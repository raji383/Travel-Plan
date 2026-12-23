package travel_plan.payment.dto.paypal;

import java.math.BigDecimal;
import java.util.UUID;

import travel_plan.payment.model.enums.PaymentMethod;

public record OrderCommand(UUID paymentId, UUID travelId, BigDecimal amount, String currency,
                           String description, String idempotencyKey, PaymentMethod method) {}
