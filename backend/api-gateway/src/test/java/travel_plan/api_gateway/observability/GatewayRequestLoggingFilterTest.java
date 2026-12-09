package travel_plan.api_gateway.observability;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import io.micrometer.tracing.Span;
import io.micrometer.tracing.TraceContext;
import io.micrometer.tracing.Tracer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;

import reactor.core.publisher.Mono;

class GatewayRequestLoggingFilterTest {
    @Test
    void usesValidRequestIdAndMicrometerContext() {
        Tracer tracer = mock(Tracer.class);
        Span span = mock(Span.class);
        TraceContext context = mock(TraceContext.class);
        when(tracer.currentSpan()).thenReturn(span);
        when(span.context()).thenReturn(context);
        when(context.traceId()).thenReturn("trace");
        when(context.spanId()).thenReturn("span");

        GatewayRequestLoggingFilter filter = new GatewayRequestLoggingFilter(tracerProvider(tracer));
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.method(HttpMethod.GET, "/api/trips")
                        .header("X-Request-ID", "request-123"));

        filter.filter(exchange, chain -> {
            exchange.getResponse().setStatusCode(HttpStatus.OK);
            return Mono.empty();
        }).block();

        assertThat(exchange.getResponse().getHeaders().getFirst("X-Request-ID"))
                .isEqualTo("request-123");
        assertThat(filter.getOrder()).isEqualTo(Integer.MAX_VALUE);
    }

    @Test
    void generatesRequestIdAndUsesB3TraceForErrorResponse() {
        GatewayRequestLoggingFilter filter = new GatewayRequestLoggingFilter(emptyTracerProvider());
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.method(HttpMethod.POST, "/api/trips")
                        .header("X-Request-ID", "invalid id")
                        .header("X-B3-TraceId", "ABCDEF0123456789"));

        filter.filter(exchange, chain -> {
            exchange.getResponse().setStatusCode(HttpStatus.INTERNAL_SERVER_ERROR);
            return Mono.empty();
        }).block();

        assertThat(exchange.getResponse().getHeaders().getFirst("X-Request-ID"))
                .matches("[A-Fa-f0-9-]{36}");
    }

    @Test
    void usesTraceparentAndClientErrorStatus() {
        GatewayRequestLoggingFilter filter = new GatewayRequestLoggingFilter(emptyTracerProvider());
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.method(HttpMethod.GET, "/missing")
                        .header("traceparent", "00-0123456789abcdef0123456789abcdef-0123456789abcdef-01"));

        filter.filter(exchange, chain -> {
            exchange.getResponse().setStatusCode(HttpStatus.NOT_FOUND);
            return Mono.empty();
        }).block();

        assertThat(exchange.getResponse().getHeaders().getFirst("X-Request-ID")).isNotBlank();
    }

    @SuppressWarnings("unchecked")
    private static ObjectProvider<Tracer> emptyTracerProvider() {
        ObjectProvider<Tracer> provider = (ObjectProvider<Tracer>) mock(ObjectProvider.class);
        when(provider.getIfAvailable()).thenReturn(null);
        return provider;
    }

    @SuppressWarnings("unchecked")
    private static ObjectProvider<Tracer> tracerProvider(Tracer tracer) {
        ObjectProvider<Tracer> provider = (ObjectProvider<Tracer>) mock(ObjectProvider.class);
        when(provider.getIfAvailable()).thenReturn(tracer);
        return provider;
    }
}
