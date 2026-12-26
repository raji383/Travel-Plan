package travel_plan.users.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record PaypalEmailRequest(
        @NotBlank(message = "PayPal email is required")
        @Email(message = "PayPal email must be valid")
        @Size(max = 127, message = "PayPal email must not exceed 127 characters")
        String paypalEmail) {}