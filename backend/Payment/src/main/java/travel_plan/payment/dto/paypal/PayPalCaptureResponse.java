package travel_plan.payment.dto.paypal;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonProperty;

public record PayPalCaptureResponse(String id, String status,
        @JsonProperty("purchase_units") List<PurchaseUnit> purchaseUnits) {
    public record PurchaseUnit(Payments payments) {}
    public record Payments(List<Capture> captures) {}
    public record Capture(String id, String status, Money amount) {}
    public record Money(@JsonProperty("currency_code") String currencyCode, String value) {}
}