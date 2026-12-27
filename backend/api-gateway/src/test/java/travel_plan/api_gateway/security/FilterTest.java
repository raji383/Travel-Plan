package travel_plan.api_gateway.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.AbstractMap;
import java.util.Base64;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Test;
import org.springframework.core.Ordered;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.data.redis.core.ReactiveHashOperations;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.web.reactive.function.client.ClientResponse;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.server.ServerWebExchange;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.SignatureException;
import org.mockito.Mockito;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

class FilterTest {

	private static final String SECRET = Base64.getEncoder()
			.encodeToString("unit-test-secret-key-unit-test-32".getBytes(StandardCharsets.UTF_8));

	@SuppressWarnings("unchecked")
	private ReactiveStringRedisTemplate redisWithState(Map<String, String> state) {
		ReactiveStringRedisTemplate redis = Mockito.mock(ReactiveStringRedisTemplate.class);
		ReactiveHashOperations<String, Object, Object> hashes = Mockito.mock(ReactiveHashOperations.class);
		Mockito.when(redis.opsForHash()).thenReturn(hashes);
		Mockito.when(hashes.entries("auth:user:user-123"))
				.thenReturn(Flux.fromIterable(state.entrySet()).map(entry ->
						new AbstractMap.SimpleEntry<Object, Object>(entry.getKey(), entry.getValue())));
		Mockito.when(hashes.putAll(Mockito.anyString(), Mockito.<Map<Object, Object>>any()))
				.thenReturn(Mono.just(true));
		Mockito.when(redis.expire(Mockito.anyString(), Mockito.any(Duration.class))).thenReturn(Mono.just(true));
		return redis;
	}

	private Filter statefulFilter(Claims claims, ReactiveStringRedisTemplate redis, WebClient.Builder client) {
		return new Filter(new StubJwtUtil(claims), new AuthorizationPolicy(), new RolePrivilegeMapper(),
				redis, client, "internal-token", "gateway-secret");
	}

	private Claims versionedClaims(Object version) {
		return Jwts.claims().subject("user-123").add("ver", version).build();
	}

	@Test
	void validatesCachedAuthStateAndForwardsTheRedisRole() {
		var redis = redisWithState(Map.of("status", "ACTIVE", "ver", "0", "role", "TRAVEL_MANAGER"));
		var exchange = exchange("/api/travels", HttpMethod.GET, "Bearer valid");
		AtomicReference<ServerWebExchange> forwarded = new AtomicReference<>();

		statefulFilter(versionedClaims(0), redis, null).filter(exchange, request -> {
			forwarded.set(request);
			return Mono.empty();
		}).block();

		assertEquals("TRAVEL_MANAGER", forwarded.get().getRequest().getHeaders().getFirst("X-Authenticated-Role"));
		assertEquals("gateway-secret", forwarded.get().getRequest().getHeaders().getFirst(Filter.GATEWAY_SECRET_HEADER));
	}

	@Test
	void rejectsMissingVersionInactiveStateAndVersionMismatch() {
		var missingVersion = exchange("/api/trips", HttpMethod.GET, "Bearer valid");
		statefulFilter(Jwts.claims().subject("user-123").build(), redisWithState(Map.of("status", "ACTIVE")), null)
				.filter(missingVersion, chain -> Mono.empty()).block();
		assertUnauthorized(missingVersion);

		for (Map<String, String> state : new Map[] {
				Map.of("status", "DELETED", "ver", "0", "role", "TRAVELER"),
				Map.of("status", "ACTIVE", "ver", "2", "role", "TRAVELER") }) {
			var rejected = exchange("/api/trips", HttpMethod.GET, "Bearer valid");
			statefulFilter(versionedClaims(0), redisWithState(state), null)
					.filter(rejected, chain -> Mono.empty()).block();
			assertUnauthorized(rejected);
		}
	}

	@Test
	void fallsBackToUsersServiceAndCachesActiveState() {
		var redis = redisWithState(Map.of());
		WebClient.Builder client = WebClient.builder().exchangeFunction(request -> Mono.just(
				ClientResponse.create(HttpStatus.OK).header("Content-Type", "application/json")
						.body("{\"tokenVersion\":0,\"role\":\"TRAVELER\",\"status\":\"ACTIVE\"}").build()));
		var exchange = exchange("/api/trips", HttpMethod.GET, "Bearer valid");
		AtomicBoolean called = new AtomicBoolean();

		statefulFilter(versionedClaims(0), redis, client).filter(exchange, chain -> {
			called.set(true);
			return Mono.empty();
		}).block();

		assertTrue(called.get());
		Mockito.verify(redis.opsForHash()).putAll("auth:user:user-123",
				Map.of("ver", "0", "role", "TRAVELER", "status", "ACTIVE"));
		Mockito.verify(redis).expire("auth:user:user-123", Duration.ofMinutes(15));
	}

	@Test
	void mapsUsersServiceLookupFailureToServiceUnavailable() {
		var redis = redisWithState(Map.of());
		WebClient.Builder client = WebClient.builder().exchangeFunction(request -> Mono.just(
				ClientResponse.create(HttpStatus.INTERNAL_SERVER_ERROR).build()));
		var exchange = exchange("/api/trips", HttpMethod.GET, "Bearer valid");

		statefulFilter(versionedClaims(0), redis, client).filter(exchange, chain -> Mono.empty()).block();

		assertEquals(HttpStatus.SERVICE_UNAVAILABLE, exchange.getResponse().getStatusCode());
	}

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

			Filter filter = filter(new StubJwtUtil((Claims) null));
			Mono<Void> result = filter.filter(exchange, sanitized -> Mono.empty());

			assertEquals(Mono.empty().blockOptional().orElse(null),
					result.blockOptional().orElse(null));
		}

		MockServerWebExchange options = MockServerWebExchange.from(
				MockServerHttpRequest.options("/anything"));
		Mono<Void> result = filter(new StubJwtUtil((Claims) null))
				.filter(options, sanitized -> Mono.empty());
		result.block();
		assertNull(options.getResponse().getStatusCode());
	}

	@Test
	void permitsRegistrationWithoutAuthenticationAndRemovesSpoofedIdentityHeaders() {
		MockServerWebExchange exchange = MockServerWebExchange.from(
				MockServerHttpRequest.post("/api/auth/register")
						.header("X-Authenticated-User-Id", "spoofed-user")
						.header("X-Authenticated-Role", "ADMIN")
						.header(Filter.GATEWAY_SECRET_HEADER, "spoofed-secret"));
		AtomicReference<ServerWebExchange> forwarded = new AtomicReference<>();

		filter(new StubJwtUtil((Claims) null))
				.filter(exchange, sanitized -> {
					forwarded.set(sanitized);
					return Mono.empty();
				})
				.block();

		assertNull(exchange.getResponse().getStatusCode());
		assertNull(forwarded.get().getRequest().getHeaders().getFirst("X-Authenticated-User-Id"));
		assertNull(forwarded.get().getRequest().getHeaders().getFirst("X-Authenticated-Role"));
		assertNull(forwarded.get().getRequest().getHeaders().getFirst(Filter.GATEWAY_SECRET_HEADER));
	}

	@Test
	void replacesSpoofedGatewaySecretWithConfiguredSecretForAuthenticatedRequests() {
		Claims claims = Jwts.claims()
				.subject("user-123")
				.add("role", "TRAVELER")
				.build();
		MockServerWebExchange exchange = MockServerWebExchange.from(
				MockServerHttpRequest.get("/api/recommendations")
						.header(HttpHeaders.AUTHORIZATION, "Bearer valid")
						.header(Filter.GATEWAY_SECRET_HEADER, "spoofed-secret"));
		AtomicReference<ServerWebExchange> forwarded = new AtomicReference<>();
		Filter filter = new Filter(
				new StubJwtUtil(claims),
				new AuthorizationPolicy(),
				new RolePrivilegeMapper(),
				null,
				null,
				"",
				"configured-secret");

		filter.filter(exchange, sanitized -> {
			forwarded.set(sanitized);
			return Mono.empty();
		}).block();

		assertEquals("configured-secret",
				forwarded.get().getRequest().getHeaders().getFirst(Filter.GATEWAY_SECRET_HEADER));
	}

	@Test
	void rejectsMissingAndMalformedAuthorizationHeaders() {
		MockServerWebExchange missing = exchange("/api/trips", HttpMethod.GET, null);
		filter(new StubJwtUtil((Claims) null)).filter(missing, chain -> Mono.empty()).block();
		assertUnauthorized(missing);

		MockServerWebExchange malformed = exchange("/api/trips", HttpMethod.GET, "Basic credentials");
		filter(new StubJwtUtil((Claims) null)).filter(malformed, chain -> Mono.empty()).block();
		assertUnauthorized(malformed);
	}

	@Test
	void rejectsClaimsWithoutAUserIdAndJwtParsingErrors() {
		Claims missingSubject = Jwts.claims()
				.add("role", "TRAVELER")
				.build();
		MockServerWebExchange missing = exchange("/api/trips", HttpMethod.GET, "Bearer token");
		filter(new StubJwtUtil(missingSubject))
				.filter(missing, chain -> Mono.empty())
				.block();
		assertUnauthorized(missing);

		MockServerWebExchange blank = exchange("/api/trips", HttpMethod.GET, "Bearer token");
		Claims blankSubject = Jwts.claims()
				.subject(" ")
				.build();
		filter(new StubJwtUtil(blankSubject))
				.filter(blank, chain -> Mono.empty())
				.block();
		assertUnauthorized(blank);

		Claims emptySubject = Jwts.claims()
				.subject("")
				.build();
		MockServerWebExchange empty = exchange("/api/trips", HttpMethod.GET, "Bearer token");
		filter(new StubJwtUtil(emptySubject))
				.filter(empty, chain -> Mono.empty())
				.block();
		assertUnauthorized(empty);

		MockServerWebExchange invalid = exchange("/api/trips", HttpMethod.GET, "Bearer bad");
		filter(StubJwtUtil.failing(new SignatureException("invalid")))
				.filter(invalid, chain -> Mono.empty())
				.block();
		assertUnauthorized(invalid);
	}

	@Test
	void rejectsUserRoleFromAdministrationEndpoints() {
		Claims claims = Jwts.claims()
				.subject("user-123")
				.add("role", "TRAVELER")
				.build();
		MockServerWebExchange exchange = exchange("/api/users", HttpMethod.GET, "Bearer valid");
		AtomicBoolean downstreamCalled = new AtomicBoolean();

		filter(new StubJwtUtil(claims))
				.filter(exchange, chain -> {
					downstreamCalled.set(true);
					return Mono.empty();
				})
				.block();

		assertEquals(HttpStatus.FORBIDDEN, exchange.getResponse().getStatusCode());
		assertTrue(exchange.getResponse().getHeaders().getContentType().toString()
				.startsWith("application/json"));
		assertFalse(downstreamCalled.get());
	}

	@Test
	void permitsAdminRoleOnAdministrationEndpoints() {
		Claims claims = Jwts.claims()
				.subject("admin-123")
				.add("role", "ADMIN")
				.build();
		MockServerWebExchange exchange = exchange("/api/users", HttpMethod.GET, "Bearer valid");
		AtomicReference<ServerWebExchange> forwarded = new AtomicReference<>();

		filter(new StubJwtUtil(claims))
				.filter(exchange, sanitized -> {
					forwarded.set(sanitized);
					return Mono.empty();
				})
				.block();

		assertNull(exchange.getResponse().getStatusCode());
		assertEquals("ADMIN",
				forwarded.get().getRequest().getHeaders().getFirst("X-Authenticated-Role"));
	}

	@Test
	void enforcesPaymentGatewayPrivileges() {
		Claims userClaims = Jwts.claims()
				.subject("user-123")
				.add("role", "TRAVELER")
				.build();
		MockServerWebExchange denied = exchange(
				"/api/payment-gateway", HttpMethod.GET, "Bearer valid");
		AtomicBoolean downstreamCalled = new AtomicBoolean();

		filter(new StubJwtUtil(userClaims))
				.filter(denied, chain -> {
					downstreamCalled.set(true);
					return Mono.empty();
				})
				.block();

		assertEquals(HttpStatus.FORBIDDEN, denied.getResponse().getStatusCode());
		assertFalse(downstreamCalled.get());

		Claims adminClaims = Jwts.claims()
				.subject("admin-123")
				.add("role", "ADMIN")
				.build();
		MockServerWebExchange allowed = exchange(
				"/api/payment-gateway/123", HttpMethod.DELETE, "Bearer valid");
		AtomicBoolean adminDownstreamCalled = new AtomicBoolean();

		filter(new StubJwtUtil(adminClaims))
				.filter(allowed, chain -> {
					adminDownstreamCalled.set(true);
					return Mono.empty();
				})
				.block();

		assertNull(allowed.getResponse().getStatusCode());
		assertTrue(adminDownstreamCalled.get());
	}

	@Test
	void enforcesTravelPrivilegesForCollectionAndPatchEndpoints() {
		Claims userClaims = Jwts.claims()
				.subject("user-123")
				.add("role", "TRAVELER")
				.build();
		MockServerWebExchange allowed = exchange("/api/travels", HttpMethod.GET, "Bearer valid");
		AtomicBoolean travelerDownstreamCalled = new AtomicBoolean();

		filter(new StubJwtUtil(userClaims))
				.filter(allowed, chain -> {
					travelerDownstreamCalled.set(true);
					return Mono.empty();
				})
				.block();

		assertNull(allowed.getResponse().getStatusCode());
		assertTrue(travelerDownstreamCalled.get());

		MockServerWebExchange denied = exchange("/api/travels", HttpMethod.POST, "Bearer valid");
		AtomicBoolean userCreateDownstreamCalled = new AtomicBoolean();
		filter(new StubJwtUtil(userClaims))
				.filter(denied, chain -> {
					userCreateDownstreamCalled.set(true);
					return Mono.empty();
				})
				.block();
		assertEquals(HttpStatus.FORBIDDEN, denied.getResponse().getStatusCode());
		assertFalse(userCreateDownstreamCalled.get());

		Claims adminClaims = Jwts.claims()
				.subject("admin-123")
				.add("role", "ADMIN")
				.build();
		MockServerWebExchange allowedManagerOperation = exchange(
				"/api/travels/123/status", HttpMethod.PATCH, "Bearer valid");
		AtomicBoolean adminDownstreamCalled = new AtomicBoolean();

		filter(new StubJwtUtil(adminClaims))
				.filter(allowedManagerOperation, chain -> {
					adminDownstreamCalled.set(true);
					return Mono.empty();
				})
				.block();

		assertNull(allowedManagerOperation.getResponse().getStatusCode());
		assertTrue(adminDownstreamCalled.get());
	}

	@Test
	void requiresManagerDashboardReadForManagerTravelIds() {
		Claims travelerClaims = Jwts.claims()
				.subject("traveler-123")
				.add("role", "TRAVELER")
				.build();
		MockServerWebExchange travelerRequest = exchange(
				"/api/travels/internal/managers/traveler-123/travels", HttpMethod.GET, "Bearer valid");
		AtomicBoolean travelerDownstreamCalled = new AtomicBoolean();

		filter(new StubJwtUtil(travelerClaims))
				.filter(travelerRequest, chain -> {
					travelerDownstreamCalled.set(true);
					return Mono.empty();
				})
				.block();

		assertEquals(HttpStatus.FORBIDDEN, travelerRequest.getResponse().getStatusCode());
		assertFalse(travelerDownstreamCalled.get());

		Claims managerClaims = Jwts.claims()
				.subject("manager-123")
				.add("role", "TRAVEL_MANAGER")
				.build();
		MockServerWebExchange managerRequest = exchange(
				"/api/travels/internal/managers/manager-123/travels", HttpMethod.GET, "Bearer valid");
		AtomicReference<ServerWebExchange> forwarded = new AtomicReference<>();

		filter(new StubJwtUtil(managerClaims))
				.filter(managerRequest, sanitized -> {
					forwarded.set(sanitized);
					return Mono.empty();
				})
				.block();

		assertNull(managerRequest.getResponse().getStatusCode());
		assertEquals("manager-123",
				forwarded.get().getRequest().getHeaders().getFirst("X-Authenticated-User-Id"));
		assertEquals("TRAVEL_MANAGER",
				forwarded.get().getRequest().getHeaders().getFirst("X-Authenticated-Role"));
	}

	@Test
	void authorizesTravelerSubscriptionsAndRestrictsTravelSubscriptionListsToManagers() {
		Claims travelerClaims = Jwts.claims()
				.subject("traveler-123")
				.add("role", "TRAVELER")
				.build();
		MockServerWebExchange mine = exchange(
				"/api/subscriptions/me", HttpMethod.GET, "Bearer valid");
		AtomicBoolean mineReachedDownstream = new AtomicBoolean();

		filter(new StubJwtUtil(travelerClaims))
				.filter(mine, chain -> {
					mineReachedDownstream.set(true);
					return Mono.empty();
				})
				.block();

		assertNull(mine.getResponse().getStatusCode());
		assertTrue(mineReachedDownstream.get());

		MockServerWebExchange create = exchange(
				"/api/travels/travel-123/subscriptions", HttpMethod.POST, "Bearer valid");
		AtomicBoolean createReachedDownstream = new AtomicBoolean();
		filter(new StubJwtUtil(travelerClaims))
				.filter(create, chain -> {
					createReachedDownstream.set(true);
					return Mono.empty();
				})
				.block();
		assertNull(create.getResponse().getStatusCode());
		assertTrue(createReachedDownstream.get());

		MockServerWebExchange travelerList = exchange(
				"/api/travels/travel-123/subscriptions", HttpMethod.GET, "Bearer valid");
		filter(new StubJwtUtil(travelerClaims))
				.filter(travelerList, chain -> Mono.empty())
				.block();
		assertEquals(HttpStatus.FORBIDDEN, travelerList.getResponse().getStatusCode());

		Claims managerClaims = Jwts.claims()
				.subject("manager-123")
				.add("role", "TRAVEL_MANAGER")
				.build();
		MockServerWebExchange managerList = exchange(
				"/api/travels/travel-123/subscriptions", HttpMethod.GET, "Bearer valid");
		AtomicBoolean managerReachedDownstream = new AtomicBoolean();
		filter(new StubJwtUtil(managerClaims))
				.filter(managerList, chain -> {
					managerReachedDownstream.set(true);
					return Mono.empty();
				})
				.block();

		assertNull(managerList.getResponse().getStatusCode());
		assertTrue(managerReachedDownstream.get());
	}

	@Test
	void enforcesFeedbackModerationDeleteForAdminsOnly() {
		Claims travelerClaims = Jwts.claims()
				.subject("traveler-123")
				.add("role", "TRAVELER")
				.build();
		MockServerWebExchange travelerDelete = exchange(
				"/api/feedback/feedback-123", HttpMethod.DELETE, "Bearer valid");
		filter(new StubJwtUtil(travelerClaims))
				.filter(travelerDelete, chain -> Mono.empty())
				.block();
		assertEquals(HttpStatus.FORBIDDEN, travelerDelete.getResponse().getStatusCode());

		Claims managerClaims = Jwts.claims()
				.subject("manager-123")
				.add("role", "TRAVEL_MANAGER")
				.build();
		MockServerWebExchange managerDelete = exchange(
				"/api/feedback/feedback-123", HttpMethod.DELETE, "Bearer valid");
		filter(new StubJwtUtil(managerClaims))
				.filter(managerDelete, chain -> Mono.empty())
				.block();
		assertEquals(HttpStatus.FORBIDDEN, managerDelete.getResponse().getStatusCode());

		Claims adminClaims = Jwts.claims()
				.subject("admin-123")
				.add("role", "ADMIN")
				.build();
		MockServerWebExchange adminDelete = exchange(
				"/api/feedback/feedback-123", HttpMethod.DELETE, "Bearer valid");
		AtomicBoolean adminDownstreamCalled = new AtomicBoolean();
		filter(new StubJwtUtil(adminClaims))
				.filter(adminDelete, chain -> {
					adminDownstreamCalled.set(true);
					return Mono.empty();
				})
				.block();
		assertNull(adminDelete.getResponse().getStatusCode());
		assertTrue(adminDownstreamCalled.get());
	}

	@Test
	void authorizesRoleRequestSubmissionForTravelersAndReviewForAdminsOnly() {
		Claims travelerClaims = Jwts.claims()
				.subject("traveler-123")
				.add("role", "TRAVELER")
				.build();
		MockServerWebExchange submit = exchange(
				"/api/traveler/role-request", HttpMethod.POST, "Bearer valid");
		AtomicBoolean travelerDownstreamCalled = new AtomicBoolean();

		filter(new StubJwtUtil(travelerClaims))
				.filter(submit, chain -> {
					travelerDownstreamCalled.set(true);
					return Mono.empty();
				})
				.block();

		assertNull(submit.getResponse().getStatusCode());
		assertTrue(travelerDownstreamCalled.get());

		MockServerWebExchange travelerList = exchange(
				"/api/users/role-requests", HttpMethod.GET, "Bearer valid");
		filter(new StubJwtUtil(travelerClaims))
				.filter(travelerList, chain -> Mono.empty())
				.block();
		assertEquals(HttpStatus.FORBIDDEN, travelerList.getResponse().getStatusCode());

		Claims managerClaims = Jwts.claims()
				.subject("manager-123")
				.add("role", "TRAVEL_MANAGER")
				.build();
		MockServerWebExchange managerSubmit = exchange(
				"/api/traveler/role-request", HttpMethod.POST, "Bearer valid");
		filter(new StubJwtUtil(managerClaims))
				.filter(managerSubmit, chain -> Mono.empty())
				.block();
		assertEquals(HttpStatus.FORBIDDEN, managerSubmit.getResponse().getStatusCode());

		MockServerWebExchange travelerReview = exchange(
				"/api/users/role-requests/request-123/approve", HttpMethod.POST, "Bearer valid");
		filter(new StubJwtUtil(travelerClaims))
				.filter(travelerReview, chain -> Mono.empty())
				.block();
		assertEquals(HttpStatus.FORBIDDEN, travelerReview.getResponse().getStatusCode());

		Claims adminClaims = Jwts.claims()
				.subject("admin-123")
				.add("role", "ADMIN")
				.build();
		MockServerWebExchange adminReview = exchange(
				"/api/users/role-requests/request-123/approve", HttpMethod.POST, "Bearer valid");
		AtomicBoolean adminDownstreamCalled = new AtomicBoolean();
		filter(new StubJwtUtil(adminClaims))
				.filter(adminReview, chain -> {
					adminDownstreamCalled.set(true);
					return Mono.empty();
				})
				.block();

		assertNull(adminReview.getResponse().getStatusCode());
		assertTrue(adminDownstreamCalled.get());
	}

	@Test
	void rejectsAdministrationMethodsWithoutAMappedPrivilege() {
		Claims claims = Jwts.claims()
				.subject("admin-123")
				.add("role", "ADMIN")
				.build();
		MockServerWebExchange exchange = exchange("/api/users/123", HttpMethod.PATCH, "Bearer valid");
		AtomicBoolean downstreamCalled = new AtomicBoolean();

		filter(new StubJwtUtil(claims))
				.filter(exchange, chain -> {
					downstreamCalled.set(true);
					return Mono.empty();
				})
				.block();

		assertEquals(HttpStatus.FORBIDDEN, exchange.getResponse().getStatusCode());
		assertFalse(downstreamCalled.get());
	}

	@Test
	void addsAuthenticatedHeadersAndSupportsMissingRole() {
		Claims claims = Jwts.claims()
				.subject("user-123")
				.add("role", "TRAVELER")
				.build();

		AtomicReference<ServerWebExchange> forwarded = new AtomicReference<>();
		MockServerWebExchange exchange = MockServerWebExchange.from(
				MockServerHttpRequest.get("/api/trips")
						.header(HttpHeaders.AUTHORIZATION, "Bearer valid")
						.header("X-Authenticated-User-Id", "client-user")
						.header("X-Authenticated-Role", "ADMIN"));
		filter(new StubJwtUtil(claims))
				.filter(exchange, sanitized -> {
					forwarded.set(sanitized);
					return Mono.empty();
				})
				.block();

		assertEquals("user-123",
				forwarded.get().getRequest().getHeaders().getFirst("X-Authenticated-User-Id"));
		assertEquals("TRAVELER",
				forwarded.get().getRequest().getHeaders().getFirst("X-Authenticated-Role"));
		assertEquals("client-user", exchange.getRequest().getHeaders().getFirst("X-Authenticated-User-Id"));

		Claims noRole = Jwts.claims()
				.subject("user-456")
				.build();
		MockServerWebExchange noRoleExchange = exchange("/api/trips", HttpMethod.GET, "Bearer valid");
		filter(new StubJwtUtil(noRole))
				.filter(noRoleExchange, sanitized -> {
					assertEquals("", sanitized.getRequest().getHeaders().getFirst("X-Authenticated-Role"));
					return Mono.empty();
				})
				.block();
	}

	@Test
	void runsAtHighestPrecedence() {
		assertEquals(Ordered.HIGHEST_PRECEDENCE, filter(new StubJwtUtil((Claims) null)).getOrder());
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

	private Filter filter(jwtUtil jwtUtil) {
		return new Filter(jwtUtil, new AuthorizationPolicy(), new RolePrivilegeMapper());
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
