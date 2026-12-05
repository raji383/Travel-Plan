package travel_plan.payment.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import travel_plan.payment.model.enums.PaymentEnvironment;
import travel_plan.payment.model.enums.PaymentProvider;

public record UpdatePaymentGatewayRequest(

        @NotNull(message = "Provider is required")
        PaymentProvider provider,

        @NotBlank(message = "Display name is required")
        @Size(max = 100, message = "Display name must not exceed 100 characters")
        String displayName,

        @NotNull(message = "Environment is required")
        PaymentEnvironment environment,

        @NotNull(message = "Enabled status is required")
        Boolean enabled
) {}