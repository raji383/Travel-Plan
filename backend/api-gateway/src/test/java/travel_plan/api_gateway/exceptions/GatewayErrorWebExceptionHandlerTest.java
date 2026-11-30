package travel_plan.api_gateway.exceptions;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.ConnectException;
import java.nio.charset.StandardCharsets;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.web.server.ResponseStatusException;

import reactor.test.StepVerifier;

class GatewayErrorWebExceptionHandlerTest {

	private final GatewayErrorWebExceptionHandler handler = new GatewayErrorWebExceptionHandler();

	@Test
	void committedResponsesArePropagatedWithoutBeingRewritten() {
		MockServerWebExchange exchange = exchangeFor(200);
		exchange.getResponse().setComplete().block();
		Throwable failure = new IllegalStateException("already written");

		StepVerifier.create(handler.handle(exchange, failure))
				.expectErrorMatches(error -> error == failure)
				.verify();
	}

	@Test
	void mapsResponseStatusExceptionsToDocumentedJsonResponses() {
		Map<Integer, String> statuses = Map.of(
				400, "BAD_REQUEST",
				401, "UNAUTHORIZED",
				403, "FORBIDDEN",
				404, "NOT_FOUND",
				409, "CONFLICT",
				405, "METHOD_NOT_ALLOWED",
				413, "PAYLOAD_TOO_LARGE",
				415, "UNSUPPORTED_MEDIA_TYPE",
				429, "TOO_MANY_REQUESTS",
				503, "SERVICE_UNAVAILABLE");

		statuses.forEach((status, code) -> {
			MockServerWebExchange exchange = exchangeFor(status);
			Throwable exception = new ResponseStatusException(HttpStatus.valueOf(status), "failure");

			handler.handle(exchange, exception).block();

			assertEquals(status, exchange.getResponse().getStatusCode().value());
			assertTrue(exchange.getResponse().getHeaders().getContentType().toString()
					.startsWith("application/json"));
			assertTrue(body(exchange).contains("\"code\":\"" + code + "\""));
		});
	}

	@Test
	void mapsConnectionFailuresToServiceUnavailable() {
		MockServerWebExchange direct = exchangeFor(200);
		handler.handle(direct, new ConnectException("down")).block();
		assertEquals(HttpStatus.SERVICE_UNAVAILABLE, direct.getResponse().getStatusCode());
		assertTrue(body(direct).contains("\"code\":\"SERVICE_UNAVAILABLE\""));

		MockServerWebExchange wrapped = exchangeFor(200);
		handler.handle(wrapped, new RuntimeException("failure", new ConnectException("down"))).block();
		assertEquals(HttpStatus.SERVICE_UNAVAILABLE, wrapped.getResponse().getStatusCode());
	}

	@Test
	void mapsUnexpectedAndUnknownStatusFailuresToFallbackResponses() {
		MockServerWebExchange unexpected = exchangeFor(200);
		handler.handle(unexpected, new IllegalArgumentException("boom")).block();
		assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, unexpected.getResponse().getStatusCode());
		String unexpectedBody = body(unexpected);
		assertTrue(unexpectedBody.contains("\"code\":\"INTERNAL_ERROR\""));
		assertTrue(unexpectedBody.contains("An unexpected error occurred"));

		MockServerWebExchange unknownClientStatus = exchangeFor(200);
		handler.handle(unknownClientStatus, new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY, "invalid"))
				.block();
		assertEquals(HttpStatus.UNPROCESSABLE_ENTITY, unknownClientStatus.getResponse().getStatusCode());
		String unknownBody = body(unknownClientStatus);
		assertTrue(unknownBody.contains("\"code\":\"REQUEST_FAILED\""));
		assertTrue(unknownBody.contains("The request could not be processed"));
	}

	private MockServerWebExchange exchangeFor(int status) {
		MockServerWebExchange exchange = MockServerWebExchange.from(MockServerHttpRequest.get("/"));
		exchange.getResponse().setStatusCode(HttpStatus.valueOf(status));
		return exchange;
	}

	private String body(MockServerWebExchange exchange) {
		return exchange.getResponse().getBody()
				.map(dataBuffer -> {
					byte[] bytes = new byte[dataBuffer.readableByteCount()];
					dataBuffer.read(bytes);
					return new String(bytes, StandardCharsets.UTF_8);
				})
				.collectList()
				.blockOptional()
				.orElse(java.util.Collections.emptyList())
				.stream()
				.collect(java.util.stream.Collectors.joining());
	}
}
