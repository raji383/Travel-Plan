package travel_plan.payment.dto.response;

import java.time.Instant;

import travel_plan.payment.model.enums.PaymentMethod;

public record PaymentMethodStat(PaymentMethod method, long paymentCount, Instant mostRecentCapture) {
}
