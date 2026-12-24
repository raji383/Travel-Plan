package travel_plan.travel.client;

import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.test.web.client.RequestMatcher;
import org.springframework.web.client.RestClient;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

class RestClientConfigTest {

    @AfterEach
    void tearDown() {
        RequestContextHolder.resetRequestAttributes();
    }

    @Test
    void forwardsIncomingHeadersWhenNotAlreadyPresent() {
        MockHttpServletRequest incoming = new MockHttpServletRequest();
        incoming.addHeader(HttpHeaders.AUTHORIZATION, "Bearer incoming");
        incoming.addHeader("X-Authenticated-User-Id", "manager-1");
        incoming.addHeader("X-Authenticated-Role", "TRAVEL_MANAGER");
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(incoming));

        RestClient.Builder builder = new RestClientConfig().restClientBuilder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo("http://search-service/api/search/travels"))
                .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer incoming"))
                .andExpect(header("X-Authenticated-User-Id", "manager-1"))
                .andExpect(header("X-Authenticated-Role", "TRAVEL_MANAGER"))
                .andRespond(withSuccess());

        builder.build().get().uri("http://search-service/api/search/travels").retrieve().toBodilessEntity();

        server.verify();
    }

    @Test
    void preservesExistingOutgoingHeadersAndSkipsBlankIncomingHeaders() {
        MockHttpServletRequest incoming = new MockHttpServletRequest();
        incoming.addHeader(HttpHeaders.AUTHORIZATION, "   ");
        incoming.addHeader("X-Authenticated-User-Id", "incoming-user");
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(incoming));

        RestClient.Builder builder = new RestClientConfig().restClientBuilder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo("http://search-service/api/search/travels"))
                .andExpect(headerDoesNotExist(HttpHeaders.AUTHORIZATION))
                .andExpect(header("X-Authenticated-User-Id", "existing-user"))
                .andExpect(header("X-Authenticated-Role", "ADMIN"))
                .andRespond(withSuccess());

        builder.build().get().uri("http://search-service/api/search/travels")
                .header("X-Authenticated-User-Id", "existing-user")
                .header("X-Authenticated-Role", "ADMIN")
                .retrieve().toBodilessEntity();

        server.verify();
    }

    @Test
    void executesRequestWithoutRequestAttributes() {
        RequestContextHolder.resetRequestAttributes();

        RestClient.Builder builder = new RestClientConfig().restClientBuilder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo("http://search-service/api/search/travels"))
                .andExpect(headerDoesNotExist(HttpHeaders.AUTHORIZATION))
                .andExpect(headerDoesNotExist("X-Authenticated-User-Id"))
                .andRespond(withSuccess());

        builder.build().get().uri("http://search-service/api/search/travels").retrieve().toBodilessEntity();

        server.verify();
    }

    private static RequestMatcher headerDoesNotExist(String name) {
        return request -> org.assertj.core.api.Assertions.assertThat(request.getHeaders().getFirst(name)).isNull();
    }
}
