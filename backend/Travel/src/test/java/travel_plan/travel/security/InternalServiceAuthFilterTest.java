package travel_plan.travel.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;

class InternalServiceAuthFilterTest {

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void authenticatesRequestsWithTheConfiguredInternalToken() throws Exception {
        var filter = new TestableInternalServiceAuthFilter("expected-token");
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/internal/subscriptions/1/payment-info");
        request.addHeader("X-Internal-Token", "expected-token");
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain chain = mock(FilterChain.class);

        filter.invoke(request, response, chain);

        assertThat(SecurityContextHolder.getContext().getAuthentication().getAuthorities())
                .extracting("authority").containsExactly("ROLE_INTERNAL_SERVICE");
        verify(chain).doFilter(request, response);
    }

    @Test
    void rejectsInvalidInternalTokensBeforeContinuing() throws Exception {
        var filter = new TestableInternalServiceAuthFilter("expected-token");
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/internal/subscriptions/1/payment-info");
        request.addHeader("X-Internal-Token", "wrong-token");
        request.addHeader("X-Authenticated-Role", "INTERNAL_SERVICE");
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain chain = mock(FilterChain.class);

        filter.invoke(request, response, chain);

        assertThat(response.getStatus()).isEqualTo(401);
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    }

    @Test
    void rejectsInternalRequestsWhenNoTokenIsConfigured() throws Exception {
        var filter = new TestableInternalServiceAuthFilter("");
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/internal/subscriptions/1/payment-info");
        request.addHeader("X-Internal-Token", "");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.invoke(request, response, mock(FilterChain.class));

        assertThat(response.getStatus()).isEqualTo(401);
    }

    private static class TestableInternalServiceAuthFilter extends InternalServiceAuthFilter {
        TestableInternalServiceAuthFilter(String token) {
            super(token);
        }

        void invoke(MockHttpServletRequest request, MockHttpServletResponse response, FilterChain chain)
                throws Exception {
            doFilterInternal(request, response, chain);
        }
    }
}
