package travel_plan.payment.model.enums;

public enum PaymentStatus {
    CREATED,          // order created at the provider, waiting for the buyer
    PROCESSING,       // buyer approved, capture in progress
    SUCCEEDED,        // money captured
    FAILED,           // declined or provider error
    CANCELLED,        // abandoned or cancelled before payment
    REFUND_PENDING,
    REFUNDED,
    REFUND_FAILED
}