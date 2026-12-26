package travel_plan.payment.helpers;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;

import travel_plan.payment.exception.ApiException;
import travel_plan.payment.model.enums.PaymentProvider;

@Component
public class PaymentProcessorRegistry {

    private final Map<PaymentProvider   , PaymentProcessor> byProvider;

    public PaymentProcessorRegistry(List<PaymentProcessor> processors) {
        this.byProvider = processors.stream()
                .collect(Collectors.toMap(PaymentProcessor::provider, Function.identity()));
    }

    public boolean supports(PaymentProvider provider) {
        return byProvider.containsKey(provider);
    }

    public PaymentProcessor get(PaymentProvider provider) {
        PaymentProcessor p = byProvider.get(provider);
        if (p == null) throw ApiException.badRequest("Unsupported payment provider: " + provider);
        return p;
    }
}