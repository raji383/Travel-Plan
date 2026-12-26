package travel_plan.payment.dto.request;

import java.util.UUID;

import jakarta.validation.constraints.NotNull;
import travel_plan.payment.model.enums.PaymentMethod;
import travel_plan.payment.model.enums.PaymentProvider;

public record CreatePaymentRequest(@NotNull UUID subscriptionId,
                                   @NotNull PaymentMethod method,
                                   @NotNull PaymentProvider provider) {}