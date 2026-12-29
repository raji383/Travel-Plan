package travel_plan.feedback.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.util.List;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

@ExtendWith(MockitoExtension.class)
class GatewayHeaderAuthFilterTest {

    @Mock private HttpServletRequest request;
    @Mock private HttpServletResponse response;
    @Mock private FilterChain filterChain;

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void doFilterInternalSetsAuthenticationFromHeaders() throws ServletException, IOException {
        SecurityContextHolder.clearContext();
        when(request.getHeader("X-Authenticated-User-Id")).thenReturn("user-1");
        when(request.getHeader("X-Authenticated-Role")).thenReturn("TRAVELER");
        when(request.getHeader("X-Internal-Gateway-Secret")).thenReturn("gateway-test");

        new GatewayHeaderAuthFilter("gateway-test").doFilterInternal(request, response, filterChain);

        var auth = SecurityContextHolder.getContext().getAuthentication();
        assertThat(auth).isInstanceOf(UsernamePasswordAuthenticationToken.class);
        assertThat(auth.getName()).isEqualTo("user-1");
        assertThat(auth.getAuthorities())
                .extracting("authority")
                .containsExactly("ROLE_TRAVELER");
        verify(filterChain).doFilter(request, response);
    }

    @Test
    void doFilterInternalSkipsWhenAuthenticationAlreadySet() throws ServletException, IOException {
        var existingAuth = new UsernamePasswordAuthenticationToken("existing", "",
                List.of(new SimpleGrantedAuthority("ROLE_ADMIN")));
        SecurityContextHolder.getContext().setAuthentication(existingAuth);

        when(request.getHeader("X-Authenticated-User-Id")).thenReturn("user-1");
        when(request.getHeader("X-Authenticated-Role")).thenReturn("TRAVELER");
        when(request.getHeader("X-Internal-Gateway-Secret")).thenReturn("gateway-test");

        new GatewayHeaderAuthFilter("gateway-test").doFilterInternal(request, response, filterChain);

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isSameAs(existingAuth);
        verify(filterChain).doFilter(request, response);
    }

    @Test
    void doFilterInternalSkipsWhenHeadersMissing() throws ServletException, IOException {
        SecurityContextHolder.clearContext();
        when(request.getHeader("X-Authenticated-User-Id")).thenReturn(null);
        when(request.getHeader("X-Authenticated-Role")).thenReturn(null);

        new GatewayHeaderAuthFilter("gateway-test").doFilterInternal(request, response, filterChain);

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
        verify(filterChain).doFilter(request, response);
    }

    @Test
    void doFilterInternalSkipsWhenHeadersBlank() throws ServletException, IOException {
        SecurityContextHolder.clearContext();
        when(request.getHeader("X-Authenticated-User-Id")).thenReturn("   ");
        when(request.getHeader("X-Authenticated-Role")).thenReturn("   ");

        new GatewayHeaderAuthFilter("gateway-test").doFilterInternal(request, response, filterChain);

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
        verify(filterChain).doFilter(request, response);
    }
}
