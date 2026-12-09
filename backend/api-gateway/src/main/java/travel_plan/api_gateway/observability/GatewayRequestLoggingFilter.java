package travel_plan.api_gateway.observability;

import java.util.UUID;

import io.micrometer.tracing.Span;
import io.micrometer.tracing.Tracer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.http.server.reactive.ServerHttpRequest;

import reactor.core.publisher.Mono;

/** Logs gateway request completion with structured fields while excluding query/body data. */
@Component
public class GatewayRequestLoggingFilter implements GlobalFilter, Ordered {
    private static final Logger log = LoggerFactory.getLogger(GatewayRequestLoggingFilter.class);
    private static final String REQUEST_ID_HEADER = "X-Request-ID";

    private final ObjectProvider<Tracer> tracerProvider;

    public GatewayRequestLoggingFilter(ObjectProvider<Tracer> tracerProvider) {
        this.tracerProvider = tracerProvider;
    }

    @Override
    public int getOrder() {
        return Ordered.LOWEST_PRECEDENCE;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        String requestId = validRequestId(exchange.getRequest().getHeaders().getFirst(REQUEST_ID_HEADER))
                ? exchange.getRequest().getHeaders().getFirst(REQUEST_ID_HEADER)
                : UUID.randomUUID().toString();
        ServerHttpRequest request = exchange.getRequest().mutate()
                .header(REQUEST_ID_HEADER, requestId)
                .build();
        ServerWebExchange correlatedExchange = exchange.mutate().request(request).build();
        correlatedExchange.getResponse().getHeaders().set(REQUEST_ID_HEADER, requestId);

        Tracer tracer = tracerProvider.getIfAvailable();
        Span currentSpan = tracer == null ? null : tracer.currentSpan();
        String incomingTraceId = incomingTraceId(exchange.getRequest());
        String traceId = currentSpan != null ? currentSpan.context().traceId()
                : !"unknown".equals(incomingTraceId) ? incomingTraceId : requestId;
        String traceIdSource = currentSpan != null ? "micrometer"
                : !"unknown".equals(incomingTraceId) ? "incoming_trace" : "request_id";
        String spanId = currentSpan == null ? "unknown" : currentSpan.context().spanId();
        long started = System.nanoTime();
        return chain.filter(correlatedExchange).doFinally(signal -> {
            int status = correlatedExchange.getResponse().getStatusCode() == null
                    ? 200
                    : correlatedExchange.getResponse().getStatusCode().value();
            long durationMs = (System.nanoTime() - started) / 1_000_000;
            java.util.Map<String, String> previousMdc = org.slf4j.MDC.getCopyOfContextMap();
            try {
                org.slf4j.MDC.put("method", request.getMethod() == null ? "UNKNOWN" : request.getMethod().name());
                org.slf4j.MDC.put("path", request.getPath().value());
                org.slf4j.MDC.put("status", Integer.toString(status));
                org.slf4j.MDC.put("duration_ms", Long.toString(durationMs));
                org.slf4j.MDC.put("request_id", requestId);
                org.slf4j.MDC.put("trace_id", traceId);
                org.slf4j.MDC.put("trace_id_source", traceIdSource);
                org.slf4j.MDC.put("span_id", spanId);
                if (status >= 500) {
                    log.error("http_request_completed");
                } else if (status >= 400) {
                    log.warn("http_request_completed");
                } else {
                    log.info("http_request_completed");
                }
            } finally {
                if (previousMdc == null) {
                    org.slf4j.MDC.clear();
                } else {
                    org.slf4j.MDC.setContextMap(previousMdc);
                }
            }
        });
    }

    private static boolean validRequestId(String value) {
        return value != null && value.matches("[A-Za-z0-9._-]{1,64}");
    }

    private static String incomingTraceId(ServerHttpRequest request) {
        String b3TraceId = request.getHeaders().getFirst("X-B3-TraceId");
        if (b3TraceId != null && b3TraceId.matches("(?i)[0-9a-f]{16}|[0-9a-f]{32}")) {
            return b3TraceId.toLowerCase();
        }
        String traceparent = request.getHeaders().getFirst("traceparent");
        if (traceparent != null && traceparent.matches("(?i)[0-9a-f]{2}-[0-9a-f]{32}-[0-9a-f]{16}-[0-9a-f]{2}")) {
            return traceparent.split("-")[1].toLowerCase();
        }
        return "unknown";
    }
}
