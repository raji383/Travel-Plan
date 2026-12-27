package travel_plan.payment.security;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@Component
public class GatewayIdentityHeaderFilter extends OncePerRequestFilter {
    private final String expectedSecret;

    public GatewayIdentityHeaderFilter(@Value("${internal.gateway.secret:${INTERNAL_GATEWAY_SECRET:}}") String expectedSecret) {
        this.expectedSecret = expectedSecret;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        boolean hasIdentity = request.getHeader("X-Authenticated-User-Id") != null
                || request.getHeader("X-Authenticated-Role") != null;
        String supplied = request.getHeader("X-Internal-Gateway-Secret");
        if (hasIdentity && (expectedSecret == null || expectedSecret.isBlank() || supplied == null
                || !MessageDigest.isEqual(expectedSecret.getBytes(StandardCharsets.UTF_8),
                        supplied.getBytes(StandardCharsets.UTF_8)))) {
            response.sendError(HttpServletResponse.SC_UNAUTHORIZED);
            return;
        }
        chain.doFilter(request, response);
    }
}
