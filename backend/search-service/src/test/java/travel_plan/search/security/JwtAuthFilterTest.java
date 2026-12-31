package travel_plan.search.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.nio.charset.StandardCharsets;
import java.util.List;

import javax.crypto.SecretKey;

import jakarta.servlet.FilterChain;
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

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

@ExtendWith(MockitoExtension.class)
class JwtAuthFilterTest {

    private static final String SECRET = "unit-test-secret-key-at-least-32-bytes-long";
    private static final SecretKey KEY = Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8));

    @Mock private HttpServletRequest request;
    @Mock private HttpServletResponse response;
    @Mock private FilterChain filterChain;

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void rejectsShortSigningSecret() {
        assertThatThrownBy(() -> new JwtAuthFilter("short", ""))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("32 bytes");
    }

    @Test
    void setsAuthenticationFromRolesClaim() throws Exception {
        SecurityContextHolder.clearContext();
        String token = Jwts.builder()
                .subject("user-1")
                .claim("roles", List.of("TRAVELER", "ADMIN"))
                .signWith(KEY)
                .compact();
        when(request.getHeader("Authorization")).thenReturn("Bearer " + token);

        new JwtAuthFilter(SECRET, "").doFilterInternal(request, response, filterChain);

        var auth = SecurityContextHolder.getContext().getAuthentication();
        assertThat(auth).isInstanceOf(UsernamePasswordAuthenticationToken.class);
        assertThat(auth.getName()).isEqualTo("user-1");
        assertThat(auth.getAuthorities()).extracting("authority")
                .containsExactly("ROLE_TRAVELER", "ROLE_ADMIN");
        verify(filterChain).doFilter(request, response);
    }

    @Test
    void fallsBackToSingleRoleClaim() throws Exception {
        SecurityContextHolder.clearContext();
        String token = Jwts.builder()
                .subject("manager-1")
                .claim("role", "TRAVEL_MANAGER")
                .signWith(KEY)
                .compact();
        when(request.getHeader("Authorization")).thenReturn("Bearer " + token);

        new JwtAuthFilter(SECRET, "").doFilterInternal(request, response, filterChain);

        assertThat(SecurityContextHolder.getContext().getAuthentication())
                .extracting("principal")
                .isEqualTo("manager-1");
        assertThat(SecurityContextHolder.getContext().getAuthentication().getAuthorities())
                .extracting("authority")
                .containsExactly("ROLE_TRAVEL_MANAGER");
        verify(filterChain).doFilter(request, response);
    }

    @Test
    void authenticatesWithoutRolesWhenRoleClaimsAreAbsent() throws Exception {
        SecurityContextHolder.clearContext();
        String token = Jwts.builder()
                .subject("user-2")
                .signWith(KEY)
                .compact();
        when(request.getHeader("Authorization")).thenReturn("Bearer " + token);

        new JwtAuthFilter(SECRET, "").doFilterInternal(request, response, filterChain);

        assertThat(SecurityContextHolder.getContext().getAuthentication().getAuthorities()).isEmpty();
        verify(filterChain).doFilter(request, response);
    }

    @Test
    void skipsWhenAuthorizationHeaderMissingOrNotBearer() throws Exception {
        SecurityContextHolder.clearContext();
        when(request.getHeader("Authorization")).thenReturn(null);

        new JwtAuthFilter(SECRET, "").doFilterInternal(request, response, filterChain);

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
        verify(filterChain).doFilter(request, response);

        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                "existing", null, List.of(new SimpleGrantedAuthority("ROLE_ADMIN"))));
        when(request.getHeader("Authorization")).thenReturn("Basic abc");

        new JwtAuthFilter(SECRET, "").doFilterInternal(request, response, filterChain);

        assertThat(SecurityContextHolder.getContext().getAuthentication().getName()).isEqualTo("existing");
    }

    @Test
    void preservesExistingAuthenticationWhenTokenInvalid() throws Exception {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                "previous", null, List.of(new SimpleGrantedAuthority("ROLE_ADMIN"))));
        when(request.getHeader("Authorization")).thenReturn("Bearer invalid.jwt.token");

        new JwtAuthFilter(SECRET, "").doFilterInternal(request, response, filterChain);

        assertThat(SecurityContextHolder.getContext().getAuthentication().getName()).isEqualTo("previous");
        verify(filterChain).doFilter(request, response);
    }

    @Test
    void preservesAuthenticationSetByInternalIndexFilter() throws Exception {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                "travel-service", null, List.of(new SimpleGrantedAuthority("ROLE_INTERNAL_INDEX"))));
        String token = Jwts.builder()
                .subject("user-1")
                .claim("roles", List.of("TRAVELER"))
                .signWith(KEY)
                .compact();
        when(request.getHeader("Authorization")).thenReturn("Bearer " + token);

        new JwtAuthFilter(SECRET, "").doFilterInternal(request, response, filterChain);

        assertThat(SecurityContextHolder.getContext().getAuthentication().getName())
                .isEqualTo("travel-service");
        assertThat(SecurityContextHolder.getContext().getAuthentication().getAuthorities())
                .extracting("authority")
                .containsExactly("ROLE_INTERNAL_INDEX");
        verify(filterChain).doFilter(request, response);
    }
}
