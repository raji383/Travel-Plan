package travel_plan.payment.config;

import java.io.IOException;

import io.micrometer.tracing.Span;
import io.micrometer.tracing.Tracer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/** Emits one structured completion event per HTTP request without logging request data. */
@Component
@Order(Ordered.LOWEST_PRECEDENCE)
public class HttpRequestLoggingFilter extends OncePerRequestFilter {
    private static final Logger log = LoggerFactory.getLogger(HttpRequestLoggingFilter.class);
    private final ObjectProvider<Tracer> tracerProvider;

    public HttpRequestLoggingFilter(ObjectProvider<Tracer> tracerProvider) {
        this.tracerProvider = tracerProvider;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return request.getRequestURI().startsWith("/actuator/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String requestId = validRequestId(request.getHeader("X-Request-ID"))
                ? request.getHeader("X-Request-ID") : java.util.UUID.randomUUID().toString();
        response.setHeader("X-Request-ID", requestId);
        Tracer tracer = tracerProvider.getIfAvailable();
        Span currentSpan = tracer == null ? null : tracer.currentSpan();
        String incomingTraceId = incomingTraceId(request);
        String traceId = currentSpan != null ? currentSpan.context().traceId()
                : !"unknown".equals(incomingTraceId) ? incomingTraceId : requestId;
        String traceIdSource = currentSpan != null ? "micrometer"
                : !"unknown".equals(incomingTraceId) ? "incoming_trace" : "request_id";
        String spanId = currentSpan == null ? "unknown" : currentSpan.context().spanId();
        java.util.Map<String, String> previousMdc = org.slf4j.MDC.getCopyOfContextMap();
        try {
            org.slf4j.MDC.put("method", request.getMethod());
            org.slf4j.MDC.put("path", request.getRequestURI());
            org.slf4j.MDC.put("request_id", requestId);
            org.slf4j.MDC.put("trace_id", traceId);
            org.slf4j.MDC.put("trace_id_source", traceIdSource);
            org.slf4j.MDC.put("span_id", spanId);
            long started = System.nanoTime();
            try {
                chain.doFilter(request, response);
            } finally {
                long durationMs = (System.nanoTime() - started) / 1_000_000;
                org.slf4j.MDC.put("status", Integer.toString(response.getStatus()));
                org.slf4j.MDC.put("duration_ms", Long.toString(durationMs));
                if (response.getStatus() >= 500) {
                    log.error("http_request_completed");
                } else if (response.getStatus() >= 400) {
                    log.warn("http_request_completed");
                } else {
                    log.info("http_request_completed");
                }
            }
        } finally {
            if (previousMdc == null) {
                org.slf4j.MDC.clear();
            } else {
                org.slf4j.MDC.setContextMap(previousMdc);
            }
        }
    }

    private static boolean validRequestId(String value) {
        return value != null && value.matches("[A-Za-z0-9._-]{1,64}");
    }

    private static String incomingTraceId(HttpServletRequest request) {
        String b3TraceId = request.getHeader("X-B3-TraceId");
        if (b3TraceId != null && b3TraceId.matches("(?i)[0-9a-f]{16}|[0-9a-f]{32}")) {
            return b3TraceId.toLowerCase();
        }
        String traceparent = request.getHeader("traceparent");
        if (traceparent != null && traceparent.matches("(?i)[0-9a-f]{2}-[0-9a-f]{32}-[0-9a-f]{16}-[0-9a-f]{2}")) {
            return traceparent.split("-")[1].toLowerCase();
        }
        return "unknown";
    }
}
