package travel_plan.payment.dto.paypal;

import com.fasterxml.jackson.annotation.JsonProperty;

public record PayPalCreatePayoutResponse(@JsonProperty("batch_header") BatchHeader batchHeader) {
    public record BatchHeader(
            @JsonProperty("payout_batch_id") String payoutBatchId,
            @JsonProperty("batch_status") String batchStatus) {}
}