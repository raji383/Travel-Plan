package travel_plan.payment.dto.request;

import java.util.Set;

import travel_plan.payment.model.enums.PaymentMethod;
import travel_plan.payment.model.enums.PaymentProvider;

public record ProviderOption(PaymentProvider provider, String displayName, Set<PaymentMethod> methods) {}
