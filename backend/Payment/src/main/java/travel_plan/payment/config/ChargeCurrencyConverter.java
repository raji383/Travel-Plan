package travel_plan.payment.config;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Locale;
import java.util.Map;

import org.springframework.stereotype.Component;

@Component
public class ChargeCurrencyConverter {

    private final String chargeCurrency;
    private final Map<String, BigDecimal> rates;

    public ChargeCurrencyConverter(PaymentProperties properties) {
        if (properties.chargeCurrency() == null || properties.chargeCurrency().isBlank()) {
            throw new IllegalStateException("payments.charge-currency must be configured");
        }
        this.chargeCurrency = properties.chargeCurrency().toUpperCase(Locale.ROOT);
        this.rates = properties.rates();
    }

    public Conversion toChargeCurrency(BigDecimal amount, String sourceCurrency) {
        if (amount == null || sourceCurrency == null || sourceCurrency.isBlank()) {
            throw new IllegalArgumentException("Amount and source currency are required");
        }
        String normalizedSource = sourceCurrency.toUpperCase(Locale.ROOT);
        if (normalizedSource.equals(chargeCurrency)) {
            return new Conversion(amount.setScale(2, RoundingMode.HALF_UP), chargeCurrency, null);
        }

        BigDecimal rate = rates == null ? null : rates.get(normalizedSource);
        if (rate == null || rate.signum() <= 0) {
            throw new IllegalStateException("No valid exchange rate configured for " + normalizedSource);
        }
        return new Conversion(amount.multiply(rate).setScale(2, RoundingMode.HALF_UP),
                chargeCurrency, rate);
    }

    public record Conversion(BigDecimal amount, String currency, BigDecimal rate) {}
}
