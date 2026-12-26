package travel_plan.payment.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import feign.RequestInterceptor;

@Configuration
public class TravelFeignConfiguration {

    @Bean
    RequestInterceptor internalTokenInterceptor(PaymentProperties properties) {
        String token = properties.internalToken();
        if (token == null || token.isBlank()) {
            throw new IllegalStateException("payments.internal-token must be configured");
        }
        return template -> template.header("X-Internal-Token", token);
    }
}
