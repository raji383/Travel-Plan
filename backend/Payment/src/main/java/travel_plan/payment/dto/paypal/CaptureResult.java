package travel_plan.payment.dto.paypal;

import java.math.BigDecimal;

public record CaptureResult(CaptureStatus status, String captureId,
                            BigDecimal amount, String currency, String failureReason) {
    public static CaptureResult failed(String reason) {
        return new CaptureResult(CaptureStatus.FAILED, null, null, null, reason);
    }
    public static CaptureResult pending() {
        return new CaptureResult(CaptureStatus.PENDING, null, null, null, null);
    }

    public static CaptureResult notApproved() {
    return new CaptureResult(CaptureStatus.NOT_APPROVED, null, null, null, null);
}
}