package travel_plan.payment.dto.paypal;

public record RefundResult(boolean accepted, String refundId, String failureReason) {}
