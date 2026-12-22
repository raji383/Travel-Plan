package travel_plan.travel.dto.request;

import java.util.UUID;

import jakarta.validation.constraints.NotNull;

public record PaymentConfirmationRequest(@NotNull UUID paymentId) {}
