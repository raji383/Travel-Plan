package travel_plan.travel.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

class GatewayHeaderAuthFilterTest {

    private final TestableGatewayHeaderAuthFilter filter = new TestableGatewayHeaderAuthFilter();

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void authenticatesOnlyWhenBothGatewayHeadersArePresent() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("X-Authenticated-User-Id", "user-42");
        request.addHeader("X-Authenticated-Role", "ADMIN");
        request.addHeader("X-Internal-Gateway-Secret", "gateway-test");
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain chain = mock(FilterChain.class);

        filter.invoke(request, response, chain);

        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        assertThat(authentication.getName()).isEqualTo("user-42");
        assertThat(authentication.getAuthorities()).extracting("authority").containsExactly("ROLE_ADMIN");
        verify(chain).doFilter(request, response);
    }

    @Test
    void missingOrBlankHeadersDoNotAuthenticateButStillContinueTheChain() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("X-Authenticated-User-Id", "user-42");
        request.addHeader("X-Authenticated-Role", "  ");
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain chain = mock(FilterChain.class);

        filter.invoke(request, response, chain);

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
        verify(chain).doFilter(request, response);
    }

    @Test
    void existingAuthenticationIsNotReplacedByGatewayHeaders() throws Exception {
        var existing = org.springframework.security.authentication.UsernamePasswordAuthenticationToken
                .authenticated("existing-user", null, java.util.List.of());
        SecurityContextHolder.getContext().setAuthentication(existing);
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("X-Authenticated-User-Id", "gateway-user");
        request.addHeader("X-Authenticated-Role", "ADMIN");
        request.addHeader("X-Internal-Gateway-Secret", "gateway-test");
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain chain = mock(FilterChain.class);

        filter.invoke(request, response, chain);

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isSameAs(existing);
        verify(chain).doFilter(request, response);
    }

    private static class TestableGatewayHeaderAuthFilter extends GatewayHeaderAuthFilter {
        TestableGatewayHeaderAuthFilter() { super("gateway-test"); }

        void invoke(MockHttpServletRequest request, MockHttpServletResponse response, FilterChain chain)
                throws Exception {
            doFilterInternal(request, response, chain);
        }
    }
}
