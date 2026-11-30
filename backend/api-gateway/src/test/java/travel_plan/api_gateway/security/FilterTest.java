package travel_plan.api_gateway.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.web.server.ServerWebExchange;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.SignatureException;
import reactor.core.publisher.Mono;

class FilterTest {

	private static final String SECRET = Base64.getEncoder()
			.encodeToString("unit-test-secret-key-unit-test-32".getBytes(StandardCharsets.UTF_8));

	@Test
	void permitsPublicGetAndPostEndpoints() {
		String[] publicPaths = {
				"/api/auth/login",
				"/api/auth/register",
				"/api/auth/2fa/verify",
				"/api/auth/2fa/email/verify",
				"/actuator/health",
				"/actuator/health/liveness"
		};

		for (String path : publicPaths) {
			HttpMethod method = path.startsWith("/api/") ? HttpMethod.POST : HttpMethod.GET;
			MockServerWebExchange exchange = MockServerWebExchange.from(
					MockServerHttpRequest.method(method, path));

			Filter filter = new Filter(new StubJwtUtil((Claims) null));
			Mono<Void> result = filter.filter(exchange, sanitized -> Mono.empty());

			assertEquals(Mono.empty().blockOptional().orElse(null),
					result.blockOptional().orElse(null));
		}

		MockServerWebExchange options = MockServerWebExchange.from(
				MockServerHttpRequest.options("/anything"));
		Mono<Void> result = new Filter(new StubJwtUtil((Claims) null))
				.filter(options, sanitized -> Mono.empty());
		result.block();
		assertEquals(HttpStatus.OK, options.getResponse().getStatusCode());
	}

	@Test
	void rejectsMissingAndMalformedAuthorizationHeaders() {
		MockServerWebExchange missing = exchange("/api/trips", HttpMethod.GET, null);
		new Filter(new StubJwtUtil((Claims) null)).filter(missing, chain -> Mono.empty()).block();
		assertUnauthorized(missing);

		MockServerWebExchange malformed = exchange("/api/trips", HttpMethod.GET, "Basic credentials");
		new Filter(new StubJwtUtil((Claims) null)).filter(malformed, chain -> Mono.empty()).block();
		assertUnauthorized(malformed);
	}

	@Test
	void rejectsClaimsWithoutAUserIdAndJwtParsingErrors() {
		Claims missingSubject = Jwts.claims();
		missingSubject.put("role", "USER");
		MockServerWebExchange missing = exchange("/api/trips", HttpMethod.GET, "Bearer token");
		new Filter(new StubJwtUtil(missingSubject))
				.filter(missing, chain -> Mono.empty())
				.block();
		assertUnauthorized(missing);

		MockServerWebExchange blank = exchange("/api/trips", HttpMethod.GET, "Bearer token");
		Claims blankSubject = Jwts.claims();
		blankSubject.setSubject(" ");
		new Filter(new StubJwtUtil(blankSubject))
				.filter(blank, chain -> Mono.empty())
				.block();
		assertUnauthorized(blank);

		MockServerWebExchange invalid = exchange("/api/trips", HttpMethod.GET, "Bearer bad");
		new Filter(StubJwtUtil.failing(new SignatureException("invalid"))).filter(invalid, chain -> Mono.empty()).block();
		assertUnauthorized(invalid);
	}

	@Test
	void addsAuthenticatedHeadersAndSupportsMissingRole() {
		Claims claims = Jwts.claims();
		claims.setSubject("user-123");
		claims.put("role", "ADMIN");

		AtomicReference<ServerWebExchange> forwarded = new AtomicReference<>();
		MockServerWebExchange exchange = exchange("/api/trips", HttpMethod.GET, "Bearer valid");
		new Filter(new StubJwtUtil(claims))
				.filter(exchange, sanitized -> {
					forwarded.set(sanitized);
					return Mono.empty();
				})
				.block();

		assertEquals("user-123",
				forwarded.get().getRequest().getHeaders().getFirst("X-Authenticated-User-Id"));
		assertEquals("ADMIN",
				forwarded.get().getRequest().getHeaders().getFirst("X-Authenticated-Role"));
		assertNull(exchange.getRequest().getHeaders().getFirst("X-Authenticated-User-Id"));

		Claims noRole = Jwts.claims();
		noRole.setSubject("user-456");
		MockServerWebExchange noRoleExchange = exchange("/api/trips", HttpMethod.GET, "Bearer valid");
		new Filter(new StubJwtUtil(noRole))
				.filter(noRoleExchange, sanitized -> {
					assertEquals("", sanitized.getRequest().getHeaders().getFirst("X-Authenticated-Role"));
					return Mono.empty();
				})
				.block();
	}

	private MockServerWebExchange exchange(String path, HttpMethod method, String authorization) {
		MockServerHttpRequest.BaseBuilder<?> builder = MockServerHttpRequest.method(method, path);
		if (authorization != null) {
			builder.header(HttpHeaders.AUTHORIZATION, authorization);
		}
		return MockServerWebExchange.from(builder);
	}

	private void assertUnauthorized(MockServerWebExchange exchange) {
		assertEquals(HttpStatus.UNAUTHORIZED, exchange.getResponse().getStatusCode());
		assertTrue(exchange.getResponse().getHeaders().getContentType().toString()
				.startsWith("application/json"));
	}

	private static class StubJwtUtil extends jwtUtil {
		private final Claims claims;
		private final RuntimeException failure;

		private StubJwtUtil(Claims claims) {
			super(SECRET);
			this.claims = claims;
			this.failure = null;
		}

		private StubJwtUtil(RuntimeException failure, boolean marker) {
			super(SECRET);
			this.claims = null;
			this.failure = failure;
		}

		private static StubJwtUtil failing(RuntimeException failure) {
			return new StubJwtUtil(failure, true);
		}

		@Override
		public Claims parseClaims(String token) {
			if (failure != null) {
				throw failure;
			}
			return claims;
		}
	}
}
