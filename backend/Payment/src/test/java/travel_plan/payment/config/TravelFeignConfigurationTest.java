package travel_plan.payment.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Map;

import org.junit.jupiter.api.Test;

import feign.RequestTemplate;
import travel_plan.payment.model.enums.PaymentEnvironment;

class TravelFeignConfigurationTest {

    @Test
    void attachesTheConfiguredInternalTokenToFeignRequests() {
        var properties = new PaymentProperties(
                PaymentEnvironment.SANDBOX, "USD", Map.of(), "shared-secret", 10, "http://localhost:3000");
        RequestTemplate request = new RequestTemplate();

        new TravelFeignConfiguration().internalTokenInterceptor(properties).apply(request);

        assertThat(request.headers().get("X-Internal-Token")).containsExactly("shared-secret");
    }

    @Test
    void rejectsMissingInternalTokenConfiguration() {
        var properties = new PaymentProperties(
                PaymentEnvironment.SANDBOX, "USD", Map.of(), " ", 10, "http://localhost:3000");

        assertThatThrownBy(() -> new TravelFeignConfiguration().internalTokenInterceptor(properties))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("payments.internal-token");
    }
}
