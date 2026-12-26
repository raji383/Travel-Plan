package travel_plan.recommendation.security;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.List;

import org.springframework.beans.factory.annotation.Value;

import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@Component
public class GatewayHeaderAuthFilter extends OncePerRequestFilter {

    public static final String GATEWAY_SECRET_HEADER = "X-Internal-Gateway-Secret";

    private final String expectedGatewaySecret;

    public GatewayHeaderAuthFilter(
            @Value("${recommendation.gateway-secret:${INTERNAL_GATEWAY_SECRET:}}")
            String expectedGatewaySecret) {
        this.expectedGatewaySecret = expectedGatewaySecret;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {

        String userId = request.getHeader("X-Authenticated-User-Id");
        String role = request.getHeader("X-Authenticated-Role");
        String suppliedSecret = request.getHeader(GATEWAY_SECRET_HEADER);

        if (gatewaySecretMatches(suppliedSecret)
                && userId != null && !userId.isBlank()
                && role != null && !role.isBlank()
                && SecurityContextHolder.getContext().getAuthentication() == null) {
            UsernamePasswordAuthenticationToken authToken =
                    new UsernamePasswordAuthenticationToken(
                            userId,
                            null,
                            List.of(new SimpleGrantedAuthority("ROLE_" + role)));

            SecurityContextHolder.getContext().setAuthentication(authToken);
        }

        filterChain.doFilter(request, response);
    }

    private boolean gatewaySecretMatches(String suppliedSecret) {
        if (expectedGatewaySecret == null || expectedGatewaySecret.isBlank()
                || suppliedSecret == null || suppliedSecret.isBlank()) {
            return false;
        }
        return MessageDigest.isEqual(
                expectedGatewaySecret.getBytes(StandardCharsets.UTF_8),
                suppliedSecret.getBytes(StandardCharsets.UTF_8));
    }
}
