package travel_plan.payment.dto.paypal;

import java.math.BigDecimal;
import java.util.UUID;

public record OrderCommand(UUID paymentId, BigDecimal amount, String currency,
                           String description, String idempotencyKey) {}