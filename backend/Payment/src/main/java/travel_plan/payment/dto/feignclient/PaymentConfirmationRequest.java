package travel_plan.payment.dto.feignclient;

import java.util.UUID;

public record PaymentConfirmationRequest(UUID paymentId) {}
