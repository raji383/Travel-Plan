package travel_plan.api_gateway.security;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;

import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.web.reactive.function.client.WebClient;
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
    private final ReactiveStringRedisTemplate reactiveRedis;
    private final WebClient.Builder webClientBuilder;
    private final String internalToken;
    private final String gatewaySecret;

    public Filter(
        jwtUtil jwtUtil,
        AuthorizationPolicy authorizationPolicy,
        RolePrivilegeMapper rolePrivilegeMapper
    ) {
        this(jwtUtil, authorizationPolicy, rolePrivilegeMapper, null, null, "", "");
    }

    @Autowired
    public Filter(
        jwtUtil jwtUtil,
        AuthorizationPolicy authorizationPolicy,
        RolePrivilegeMapper rolePrivilegeMapper,
        ReactiveStringRedisTemplate reactiveRedis,
        WebClient.Builder webClientBuilder,
        @Value("${app.internal-token:}") String internalToken,
        @Value("${internal.gateway.secret:${INTERNAL_GATEWAY_SECRET:}}") String gatewaySecret
    ) {
        this.jwtUtil = jwtUtil;
        this.authorizationPolicy = authorizationPolicy;
        this.rolePrivilegeMapper = rolePrivilegeMapper;
        this.reactiveRedis = reactiveRedis;
        this.webClientBuilder = webClientBuilder;
        this.internalToken = internalToken;
        this.gatewaySecret = gatewaySecret;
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
                headers.remove("X-Internal-Token");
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
            Object verClaim = claims.get("ver");

            if (userId == null || userId.isBlank()) {
                return unauthorized(sanitizedExchange);
            }

            if (reactiveRedis == null) {
                String role = claims.get("role", String.class);
                return authorizeAndForward(sanitizedExchange, chain, userId, role == null ? "" : role);
            }
            if (verClaim == null) {
                return unauthorized(sanitizedExchange);
            }

            String jwtVer = verClaim.toString();
            String key = "auth:user:" + userId;
            Mono<Map<String, String>> authState = reactiveRedis.opsForHash().entries(key)
                .collectMap(entry -> entry.getKey().toString(), entry -> entry.getValue().toString())
                .flatMap(state -> state.isEmpty()
                    ? fetchAndCacheFromUsersService(userId)
                    : Mono.just(state))
                .onErrorResume(error -> Mono.just(Map.of("status", "AUTH_STATE_ERROR")));

            return authState.flatMap(state -> {
                if ("AUTH_STATE_ERROR".equals(state.get("status"))) {
                    return writeError(sanitizedExchange, HttpStatus.SERVICE_UNAVAILABLE,
                        "{\"code\":\"AUTH_STATE_UNAVAILABLE\",\"message\":\"Authentication state unavailable\",\"details\":{}}"
                            .getBytes(StandardCharsets.UTF_8));
                }
                if (!"ACTIVE".equals(state.get("status"))) {
                    return unauthorized(sanitizedExchange);
                }
                if (!jwtVer.equals(state.get("ver"))) {
                    return unauthorized(sanitizedExchange);
                }

                return authorizeAndForward(sanitizedExchange, chain, userId, state.get("role"));
            });

        } catch (JwtException | IllegalArgumentException exception) {
            return unauthorized(sanitizedExchange);
        }
    }

    private Mono<Void> authorizeAndForward(ServerWebExchange sanitizedExchange, GatewayFilterChain chain,
            String userId, String role) {
            String forwardedRole = role == null ? "" : role;
            String path = sanitizedExchange.getRequest().getPath().value();
            HttpMethod method = sanitizedExchange.getRequest().getMethod();

            // Centralized authorization for administration endpoints
            if (authorizationPolicy.isProtectedAdministrationPath(path)) {

                var requiredPrivilege =
                    authorizationPolicy.requiredPrivilege(method, path);

                if (requiredPrivilege.isEmpty()
                    || !rolePrivilegeMapper.hasPrivilege(
                        forwardedRole,
                        requiredPrivilege.get()
                    )) {
                    return forbidden(sanitizedExchange);
                }
            }

            ServerWebExchange authenticatedExchange =
                sanitizedExchange.mutate()
                    .request(request -> request.headers(headers -> {
                        headers.set("X-Authenticated-User-Id", userId);
                        headers.set("X-Authenticated-Role", forwardedRole);
                        if (gatewaySecret != null && !gatewaySecret.isBlank()) {
                            headers.set(GATEWAY_SECRET_HEADER, gatewaySecret);
                        }
                    }))
                    .build();

            return chain.filter(authenticatedExchange);
    }

    private Mono<Map<String, String>> fetchAndCacheFromUsersService(String userId) {
        if (webClientBuilder == null) {
            return Mono.error(new IllegalStateException("Users auth-state client unavailable"));
        }

        String key = "auth:user:" + userId;
        return webClientBuilder.build()
                .get()
                .uri("http://users/internal/auth/users/{id}/state", userId)
                .header("X-Internal-Token", internalToken)
                .exchangeToMono(response -> {
                    if (response.statusCode().value() == 404) {
                        Map<String, String> deleted = Map.of("status", "DELETED");
                        return reactiveRedis.opsForHash().putAll(key, deleted)
                                .then(reactiveRedis.expire(key, Duration.ofHours(2)))
                                .thenReturn(deleted);
                    }
                    if (!response.statusCode().is2xxSuccessful()) {
                        return Mono.error(new IllegalStateException("Users auth-state lookup failed"));
                    }
                    return response.bodyToMono(Map.class).flatMap(body -> {
                        Map<String, String> state = Map.of(
                                "ver", String.valueOf(body.get("tokenVersion")),
                                "role", body.get("role").toString(),
                                "status", body.get("status").toString());
                        return reactiveRedis.opsForHash().putAll(key, state)
                                .then(reactiveRedis.expire(key, Duration.ofMinutes(15)))
                                .thenReturn(state);
                    });
                });
    }

    private boolean isPublic(ServerWebExchange exchange) {
        String path = exchange.getRequest().getPath().value();
        HttpMethod method = exchange.getRequest().getMethod();

        if (method == HttpMethod.OPTIONS) {
            return true;
        }

        if (method == HttpMethod.POST && (
            path.equals("/api/auth/login")
            || path.equals("/api/auth/refresh")
            || path.equals("/api/auth/logout")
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