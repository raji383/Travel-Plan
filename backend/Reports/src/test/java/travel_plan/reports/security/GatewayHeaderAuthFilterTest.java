package travel_plan.reports.security;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

class GatewayHeaderAuthFilterTest {

    private final GatewayHeaderAuthFilter filter = new GatewayHeaderAuthFilter("test-gateway-secret");

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void authenticatesFromGatewayHeaders() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("X-Authenticated-User-Id", "user-1");
        request.addHeader("X-Authenticated-Role", "TRAVELER");
        request.addHeader(GatewayHeaderAuthFilter.GATEWAY_SECRET_HEADER, "test-gateway-secret");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, new MockFilterChain());

        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        assertThat(authentication).isNotNull();
        assertThat(authentication.getName()).isEqualTo("user-1");
        assertThat(authentication.getAuthorities())
                .extracting(Object::toString)
                .containsExactly("ROLE_TRAVELER");
    }

    @Test
    void rejectsHeadersWithoutValidGatewaySecret() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("X-Authenticated-User-Id", "spoofed");
        request.addHeader("X-Authenticated-Role", "ADMIN");
        request.addHeader(GatewayHeaderAuthFilter.GATEWAY_SECRET_HEADER, "wrong");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, new MockFilterChain());

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    }

    @Test
    void ignoresMissingGatewayHeaders() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("X-Authenticated-User-Id", "user-1");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, new MockFilterChain());

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    }

    @Test
    void ignoresBlankUserIdOrRole() throws Exception {
        MockHttpServletRequest blankUser = new MockHttpServletRequest();
        blankUser.addHeader("X-Authenticated-User-Id", " ");
        blankUser.addHeader("X-Authenticated-Role", "TRAVELER");
        blankUser.addHeader(GatewayHeaderAuthFilter.GATEWAY_SECRET_HEADER, "test-gateway-secret");
        filter.doFilter(blankUser, new MockHttpServletResponse(), new MockFilterChain());
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();

        MockHttpServletRequest blankRole = new MockHttpServletRequest();
        blankRole.addHeader("X-Authenticated-User-Id", "user-1");
        blankRole.addHeader("X-Authenticated-Role", "");
        blankRole.addHeader(GatewayHeaderAuthFilter.GATEWAY_SECRET_HEADER, "test-gateway-secret");
        filter.doFilter(blankRole, new MockHttpServletResponse(), new MockFilterChain());
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    }

    @Test
    void doesNotOverwriteExistingAuthentication() throws Exception {
        SecurityContextHolder.getContext().setAuthentication(
                new org.springframework.security.authentication.UsernamePasswordAuthenticationToken(
                        "existing", null, java.util.List.of()));
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("X-Authenticated-User-Id", "user-1");
        request.addHeader("X-Authenticated-Role", "TRAVELER");
        request.addHeader(GatewayHeaderAuthFilter.GATEWAY_SECRET_HEADER, "test-gateway-secret");

        filter.doFilter(request, new MockHttpServletResponse(), new MockFilterChain());

        assertThat(SecurityContextHolder.getContext().getAuthentication().getName())
                .isEqualTo("existing");
    }

    @Test
    void rejectsRequestsWhenExpectedSecretIsNotConfigured() throws Exception {
        GatewayHeaderAuthFilter unconfigured = new GatewayHeaderAuthFilter(" ");
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("X-Authenticated-User-Id", "user-1");
        request.addHeader("X-Authenticated-Role", "TRAVELER");
        request.addHeader(GatewayHeaderAuthFilter.GATEWAY_SECRET_HEADER, "test-gateway-secret");

        unconfigured.doFilter(request, new MockHttpServletResponse(), new MockFilterChain());

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    }

    @Test
    void rejectsMissingSuppliedSecret() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("X-Authenticated-User-Id", "user-1");
        request.addHeader("X-Authenticated-Role", "TRAVELER");

        filter.doFilter(request, new MockHttpServletResponse(), new MockFilterChain());

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    }
}
