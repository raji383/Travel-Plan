package travel_plan.payment.dto.paypal;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

public record PayPalCreateOrderResponse(
    String id,
    String status,
    List<Link> links
) {
    public record Link(
        String href,
        String rel,
        String method
    ) {
        @JsonProperty("href")
        public String href() {
            return href;
        }
    }
}