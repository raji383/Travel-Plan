package travel_plan.travel.service.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

import feign.RequestTemplate;

class PaymentFeignConfigurationTest {

    @Test
    void attachesTheSharedInternalToken() {
        var request = new RequestTemplate();

        new PaymentFeignConfiguration().paymentInternalTokenInterceptor("shared-secret").apply(request);

        assertThat(request.headers()).containsEntry("X-Internal-Token", java.util.List.of("shared-secret"));
    }

    @Test
    void refusesToCreateTheClientWithoutAConfiguredToken() {
        assertThatThrownBy(() -> new PaymentFeignConfiguration().paymentInternalTokenInterceptor(" "))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("INTERNAL_TOKEN");
    }
}
