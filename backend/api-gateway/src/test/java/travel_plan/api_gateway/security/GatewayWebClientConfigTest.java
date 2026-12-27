package travel_plan.api_gateway.security;

import static org.junit.jupiter.api.Assertions.assertNotNull;

import org.junit.jupiter.api.Test;
import org.springframework.web.reactive.function.client.WebClient;

class GatewayWebClientConfigTest {
    @Test
    void createsAWebClientBuilder() {
        WebClient.Builder builder = new GatewayWebClientConfig().loadBalancedWebClientBuilder();

        assertNotNull(builder);
        assertNotNull(builder.build());
    }
}
