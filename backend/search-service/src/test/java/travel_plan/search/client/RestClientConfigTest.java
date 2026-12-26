package travel_plan.search.client;

import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

class RestClientConfigTest {

    @AfterEach
    void tearDown() {
        RequestContextHolder.resetRequestAttributes();
        SecurityContextHolder.clearContext();
    }

    @Test
    void forwardsAuthorizationAndAuthenticatedIdentityHeaders() {
        MockHttpServletRequest incoming = new MockHttpServletRequest();
        incoming.addHeader(HttpHeaders.AUTHORIZATION, "Bearer incoming-token");
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(incoming));
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                "manager-1", null, List.of(new SimpleGrantedAuthority("ROLE_TRAVEL_MANAGER"))));

        RestClient.Builder builder = new RestClientConfig().restClientBuilder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo("http://travel/api/test"))
                .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer incoming-token"))
                .andExpect(header("X-Authenticated-User-Id", "manager-1"))
                .andExpect(header("X-Authenticated-Role", "TRAVEL_MANAGER"))
                .andRespond(withSuccess());

        builder.build().get().uri("http://travel/api/test").retrieve().toBodilessEntity();

        server.verify();
    }

    @Test
    void doesNotForwardHeadersWhenAbsentOrAnonymous() {
        SecurityContextHolder.getContext().setAuthentication(new AnonymousAuthenticationToken(
                "anonymous", "anonymousUser", List.of(new SimpleGrantedAuthority("ROLE_ANONYMOUS"))));

        RestClient.Builder builder = new RestClientConfig().restClientBuilder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo("http://travel/api/test"))
                .andExpect(headerDoesNotExist(HttpHeaders.AUTHORIZATION))
                .andExpect(headerDoesNotExist("X-Authenticated-User-Id"))
                .andExpect(headerDoesNotExist("X-Authenticated-Role"))
                .andRespond(withSuccess());

        builder.build().get().uri("http://travel/api/test").retrieve().toBodilessEntity();

        server.verify();
    }

    @Test
    void leavesExistingOutgoingHeadersUntouched() {
        MockHttpServletRequest incoming = new MockHttpServletRequest();
        incoming.addHeader(HttpHeaders.AUTHORIZATION, "Bearer incoming-token");
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(incoming));
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                "manager-1", null, List.of(new SimpleGrantedAuthority("ROLE_TRAVEL_MANAGER"))));

        RestClient.Builder builder = new RestClientConfig().restClientBuilder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo("http://travel/api/test"))
                .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer outgoing-token"))
                .andExpect(header("X-Authenticated-User-Id", "existing-user"))
                .andExpect(header("X-Authenticated-Role", "ADMIN"))
                .andRespond(withSuccess());

        builder.build().get().uri("http://travel/api/test")
                .header(HttpHeaders.AUTHORIZATION, "Bearer outgoing-token")
                .header("X-Authenticated-User-Id", "existing-user")
                .header("X-Authenticated-Role", "ADMIN")
                .retrieve().toBodilessEntity();

        server.verify();
    }

    private static org.springframework.test.web.client.RequestMatcher headerDoesNotExist(String name) {
        return request -> org.assertj.core.api.Assertions.assertThat(request.getHeaders().getFirst(name)).isNull();
    }
}
