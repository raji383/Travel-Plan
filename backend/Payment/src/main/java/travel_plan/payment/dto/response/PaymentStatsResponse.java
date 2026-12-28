package travel_plan.payment.dto.response;

import travel_plan.payment.model.enums.PaymentMethod;

public record PaymentStatsResponse(PaymentMethod preferredPaymentMethod) {
}
