package travel_plan.payment.config;

import java.math.BigDecimal;
import java.util.Map;

import org.springframework.boot.context.properties.ConfigurationProperties;

import travel_plan.payment.model.enums.PaymentEnvironment;

@ConfigurationProperties(prefix = "payments")
public record PaymentProperties(
                PaymentEnvironment environment,
                String chargeCurrency, // USD
                Map<String, BigDecimal> rates, // MAD -> 0.10 (1 MAD = 0.10 USD)
                String internalToken, // shared secret between services
                int maxNotifyAttempts,
                String frontendBaseUrl) {
}