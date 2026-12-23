package travel_plan.travel.service.client;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import feign.RequestInterceptor;

@Configuration
public class PaymentFeignConfiguration {

    @Bean
    RequestInterceptor paymentInternalTokenInterceptor(@Value("${INTERNAL_TOKEN:}") String token) {
        if (token == null || token.isBlank()) {
            throw new IllegalStateException("INTERNAL_TOKEN must be configured for Payment calls");
        }
        return template -> template.header("X-Internal-Token", token);
    }
}
