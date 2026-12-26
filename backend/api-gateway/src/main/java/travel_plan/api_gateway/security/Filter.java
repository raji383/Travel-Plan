package travel_plan.api_gateway.security;

import java.nio.charset.StandardCharsets;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import reactor.core.publisher.Mono;

@Component
public class Filter implements GlobalFilter, Ordered {

    private static final byte[] UNAUTHORIZED_BODY =
        "{\"code\":\"UNAUTHORIZED\",\"message\":\"Authentication required\",\"details\":{}}"
            .getBytes(StandardCharsets.UTF_8);

    private static final byte[] FORBIDDEN_BODY =
        "{\"code\":\"FORBIDDEN\",\"message\":\"Insufficient privileges\",\"details\":{}}"
            .getBytes(StandardCharsets.UTF_8);

    public static final String GATEWAY_SECRET_HEADER = "X-Internal-Gateway-Secret";

    private final jwtUtil jwtUtil;
    private final AuthorizationPolicy authorizationPolicy;
    private final RolePrivilegeMapper rolePrivilegeMapper;
    private final String gatewaySecret;

    @Autowired
    public Filter(
        jwtUtil jwtUtil,
        AuthorizationPolicy authorizationPolicy,
        RolePrivilegeMapper rolePrivilegeMapper,
        @Value("${internal.gateway.secret:${INTERNAL_GATEWAY_SECRET:}}") String gatewaySecret
    ) {
        this.jwtUtil = jwtUtil;
        this.authorizationPolicy = authorizationPolicy;
        this.rolePrivilegeMapper = rolePrivilegeMapper;
        this.gatewaySecret = gatewaySecret;
    }

    public Filter(
        jwtUtil jwtUtil,
        AuthorizationPolicy authorizationPolicy,
        RolePrivilegeMapper rolePrivilegeMapper
    ) {
        this(jwtUtil, authorizationPolicy, rolePrivilegeMapper, "");
    }

    @Override
    public Mono<Void> filter(
        ServerWebExchange exchange,
        GatewayFilterChain chain
    ) {
        ServerHttpRequest cleanedRequest = exchange.getRequest()
            .mutate()
            .headers(headers -> {
                headers.remove("X-Authenticated-User-Id");
                headers.remove("X-Authenticated-Role");
                headers.remove(GATEWAY_SECRET_HEADER);
            })
            .build();

        ServerWebExchange sanitizedExchange = exchange.mutate()
            .request(cleanedRequest)
            .build();

        if (isPublic(sanitizedExchange)) {
            return chain.filter(sanitizedExchange);
        }

        String authorization = sanitizedExchange.getRequest()
            .getHeaders()
            .getFirst(HttpHeaders.AUTHORIZATION);

        if (authorization == null || !authorization.startsWith("Bearer ")) {
            return unauthorized(sanitizedExchange);
        }

        try {
            Claims claims = jwtUtil.parseClaims(authorization.substring(7));

            String userId = claims.getSubject();

            if (userId == null || userId.isBlank()) {
                return unauthorized(sanitizedExchange);
            }

            Object roleClaim = claims.get("role");
            String role = roleClaim != null ? roleClaim.toString() : "";

            String path = sanitizedExchange.getRequest().getPath().value();
            HttpMethod method = sanitizedExchange.getRequest().getMethod();

            // Centralized authorization for administration endpoints
            if (authorizationPolicy.isProtectedAdministrationPath(path)) {

                var requiredPrivilege =
                    authorizationPolicy.requiredPrivilege(method, path);

                if (requiredPrivilege.isEmpty()
                    || !rolePrivilegeMapper.hasPrivilege(
                        role,
                        requiredPrivilege.get()
                    )) {
                    return forbidden(sanitizedExchange);
                }
            }

            ServerWebExchange authenticatedExchange =
                sanitizedExchange.mutate()
                    .request(request -> request.headers(headers -> {
                        headers.set("X-Authenticated-User-Id", userId);
                        headers.set("X-Authenticated-Role", role);
                        if (gatewaySecret != null && !gatewaySecret.isBlank()) {
                            headers.set(GATEWAY_SECRET_HEADER, gatewaySecret);
                        }
                    }))
                    .build();

            return chain.filter(authenticatedExchange);

        } catch (JwtException | IllegalArgumentException exception) {
            return unauthorized(sanitizedExchange);
        }
    }

    private boolean isPublic(ServerWebExchange exchange) {
        String path = exchange.getRequest().getPath().value();
        HttpMethod method = exchange.getRequest().getMethod();

        if (method == HttpMethod.OPTIONS) {
            return true;
        }

        if (method == HttpMethod.POST && (
            path.equals("/api/auth/login")
            || path.equals("/api/auth/register")
            || path.equals("/api/auth/2fa/verify")
            || path.equals("/api/auth/2fa/email/verify")
        )) {
            return true;
        }

        return path.equals("/actuator/health")
            || path.startsWith("/actuator/health/");
    }

    private Mono<Void> unauthorized(ServerWebExchange exchange) {
        return writeError(
            exchange,
            HttpStatus.UNAUTHORIZED,
            UNAUTHORIZED_BODY
        );
    }

    private Mono<Void> forbidden(ServerWebExchange exchange) {
        return writeError(
            exchange,
            HttpStatus.FORBIDDEN,
            FORBIDDEN_BODY
        );
    }

    private Mono<Void> writeError(
        ServerWebExchange exchange,
        HttpStatus status,
        byte[] body
    ) {
        exchange.getResponse().setStatusCode(status);
        exchange.getResponse().getHeaders()
            .setContentType(MediaType.APPLICATION_JSON);

        DataBuffer buffer = exchange.getResponse()
            .bufferFactory()
            .wrap(body);

        return exchange.getResponse().writeWith(Mono.just(buffer));
    }

    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE;
    }
}