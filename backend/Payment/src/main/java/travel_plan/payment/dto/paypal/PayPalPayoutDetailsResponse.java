package travel_plan.payment.dto.paypal;

import java.util.List;
import com.fasterxml.jackson.annotation.JsonProperty;

public record PayPalPayoutDetailsResponse(
        @JsonProperty("batch_header") BatchHeader batchHeader,
        List<PayoutItem> items) {
    public record BatchHeader(
            @JsonProperty("payout_batch_id") String payoutBatchId,
            @JsonProperty("batch_status") String batchStatus) {}

    public record PayoutItem(
            @JsonProperty("payout_item_id") String payoutItemId,
            @JsonProperty("transaction_status") String transactionStatus,
            @JsonProperty("payout_item") PayoutItemBody payoutItem) {}

    public record PayoutItemBody(
            @JsonProperty("sender_item_id") String senderItemId) {}
}