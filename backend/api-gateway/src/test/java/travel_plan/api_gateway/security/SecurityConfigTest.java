package travel_plan.api_gateway.security;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.web.server.SecurityWebFilterChain;
import org.springframework.web.server.WebHandler;
import org.springframework.web.server.handler.DefaultWebFilterChain;

class SecurityConfigTest {

    @Test
    void allowsUnauthenticatedLoginPostWithoutCsrfToken() {
        assertUnauthenticatedRequestIsAllowed(MockServerWebExchange.from(
                MockServerHttpRequest.post("/api/auth/login")));
    }

    @Test
    void allowsUnauthenticatedActuatorHealthProbe() {
        assertUnauthenticatedRequestIsAllowed(MockServerWebExchange.from(
                MockServerHttpRequest.get("/actuator/health/readiness")));
    }

    private void assertUnauthenticatedRequestIsAllowed(MockServerWebExchange exchange) {
        SecurityWebFilterChain securityChain = new SecurityConfig()
                .securityWebFilterChain(ServerHttpSecurity.http());

        WebHandler handler = request -> {
            request.getResponse().setStatusCode(HttpStatus.NO_CONTENT);
            return request.getResponse().setComplete();
        };
        new DefaultWebFilterChain(handler, securityChain.getWebFilters().collectList().block())
                .filter(exchange)
                .block();

        assertEquals(HttpStatus.NO_CONTENT, exchange.getResponse().getStatusCode());
    }
}
