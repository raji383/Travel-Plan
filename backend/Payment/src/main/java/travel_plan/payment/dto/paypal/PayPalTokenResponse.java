package travel_plan.payment.dto.paypal;

import com.fasterxml.jackson.annotation.JsonProperty;

public record PayPalTokenResponse(

        @JsonProperty("scope")
        String scope,

        @JsonProperty("access_token")
        String accessToken,

        @JsonProperty("token_type")
        String tokenType,

        @JsonProperty("expires_in")
        Long expiresIn
) {
}