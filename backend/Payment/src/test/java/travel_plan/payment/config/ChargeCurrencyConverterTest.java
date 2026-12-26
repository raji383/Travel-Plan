package travel_plan.payment.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.util.Map;

import org.junit.jupiter.api.Test;

import travel_plan.payment.model.enums.PaymentEnvironment;

class ChargeCurrencyConverterTest {

    @Test
    void convertsConfiguredSourceCurrencyToChargeCurrency() {
        var converter = new ChargeCurrencyConverter(properties(Map.of("MAD", new BigDecimal("0.10"))));

        var result = converter.toChargeCurrency(new BigDecimal("123.45"), "mad");

        assertThat(result.amount()).isEqualByComparingTo("12.35");
        assertThat(result.currency()).isEqualTo("USD");
        assertThat(result.rate()).isEqualByComparingTo("0.10");
    }

    @Test
    void keepsChargeCurrencyWithoutNeedingAnExchangeRate() {
        var converter = new ChargeCurrencyConverter(properties(Map.of()));

        var result = converter.toChargeCurrency(new BigDecimal("12.345"), "usd");

        assertThat(result.amount()).isEqualByComparingTo("12.35");
        assertThat(result.currency()).isEqualTo("USD");
    }

    @Test
    void rejectsUnconfiguredExchangeRates() {
        var converter = new ChargeCurrencyConverter(properties(Map.of()));

        assertThatThrownBy(() -> converter.toChargeCurrency(BigDecimal.ONE, "EUR"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("EUR");
    }

    @Test
    void rejectsMissingCurrencyAndInvalidChargeCurrencyConfiguration() {
        var converter = new ChargeCurrencyConverter(properties(Map.of()));

        assertThatThrownBy(() -> converter.toChargeCurrency(BigDecimal.ONE, " "))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new ChargeCurrencyConverter(
                new PaymentProperties(PaymentEnvironment.SANDBOX, null, Map.of(), "token", 10, "http://localhost:3000")))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("charge-currency");
    }

    private static PaymentProperties properties(Map<String, BigDecimal> rates) {
        return new PaymentProperties(PaymentEnvironment.SANDBOX, "USD", rates, "token", 10, "http://localhost:3000");
    }
}
