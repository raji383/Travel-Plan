package travel_plan.recommendation.config;

import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

class RestClientConfigTest {

    @AfterEach
    void clearRequestContext() {
        RequestContextHolder.resetRequestAttributes();
    }

    @Test
    void forwardsInternalGatewaySecretFromIncomingRequest() {
        RestClient.Builder builder = new RestClientConfig().restClientBuilder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        MockHttpServletRequest incoming = new MockHttpServletRequest();
        incoming.addHeader("X-Internal-Gateway-Secret", "gateway-test-secret");
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(incoming));

        server.expect(requestTo("http://recommendation-client.test/check"))
                .andExpect(header("X-Internal-Gateway-Secret", "gateway-test-secret"))
                .andRespond(withSuccess());

        builder.baseUrl("http://recommendation-client.test")
                .build()
                .get()
                .uri("/check")
                .retrieve()
                .toBodilessEntity();

        server.verify();
    }
}
