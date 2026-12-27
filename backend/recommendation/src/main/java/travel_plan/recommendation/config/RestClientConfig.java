package travel_plan.recommendation.config;

import org.springframework.cloud.client.loadbalancer.LoadBalanced;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.web.client.RestClient;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import jakarta.servlet.http.HttpServletRequest;

@Configuration
public class RestClientConfig {

    @Bean
    @LoadBalanced
    public RestClient.Builder restClientBuilder() {
        return RestClient.builder().requestInterceptor((request, body, execution) -> {
            RequestAttributes attributes = RequestContextHolder.getRequestAttributes();
            if (attributes instanceof ServletRequestAttributes servletAttributes) {
                HttpServletRequest incoming = servletAttributes.getRequest();
                copyHeader(incoming, request.getHeaders(), HttpHeaders.AUTHORIZATION);
                copyHeader(incoming, request.getHeaders(), "X-Authenticated-User-Id");
                copyHeader(incoming, request.getHeaders(), "X-Authenticated-Role");
                copyHeader(incoming, request.getHeaders(), "X-Internal-Gateway-Secret");
            }
            return execution.execute(request, body);
        });
    }

    private static void copyHeader(
            HttpServletRequest incoming,
            HttpHeaders outgoing,
            String name) {
        String value = incoming.getHeader(name);
        if (value != null && !value.isBlank() && outgoing.getFirst(name) == null) {
            outgoing.set(name, value);
        }
    }
}
