package travel_plan.payment.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import io.micrometer.tracing.Span;
import io.micrometer.tracing.TraceContext;
import io.micrometer.tracing.Tracer;
import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class HttpRequestLoggingFilterTest {

    @Test
    void doesNotFilterActuatorRequests() {
        HttpRequestLoggingFilter filter = new HttpRequestLoggingFilter(emptyTracerProvider());
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/actuator/health");

        assertThat(filter.shouldNotFilter(request)).isTrue();
    }

    @Test
    void logsSuccessfulRequestAndUsesRequestIdAsFallback() throws Exception {
        HttpRequestLoggingFilter filter = new HttpRequestLoggingFilter(emptyTracerProvider());
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/payment-gateway");
        request.addHeader("X-Request-ID", "invalid id");
        MockHttpServletResponse response = new MockHttpServletResponse();
        MDC.put("existing", "value");

        try {
            filter.doFilter(request, response, successfulChain());

            assertThat(response.getHeader("X-Request-ID"))
                    .matches("[A-Fa-f0-9-]{36}");
            assertThat(MDC.get("existing")).isEqualTo("value");
            assertThat(MDC.get("method")).isNull();
        } finally {
            MDC.clear();
        }
    }

    @Test
    void usesB3TraceAndLogsServerError() throws Exception {
        HttpRequestLoggingFilter filter = new HttpRequestLoggingFilter(emptyTracerProvider());
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/payment-gateway");
        request.addHeader("X-Request-ID", "request-123");
        request.addHeader("X-B3-TraceId", "ABCDEF0123456789");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, statusChain(500));

        assertThat(response.getHeader("X-Request-ID")).isEqualTo("request-123");
        assertThat(MDC.get("trace_id")).isNull();
    }

    @Test
    void usesTraceparentAndLogsClientError() throws Exception {
        HttpRequestLoggingFilter filter = new HttpRequestLoggingFilter(emptyTracerProvider());
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/payment-gateway/missing");
        request.addHeader("traceparent", "00-0123456789abcdef0123456789abcdef-0123456789abcdef-01");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, statusChain(404));

        assertThat(response.getHeader("X-Request-ID")).isNotBlank();
    }

    @Test
    void usesMicrometerTraceContext() throws Exception {
        Tracer tracer = mock(Tracer.class);
        Span span = mock(Span.class);
        TraceContext context = mock(TraceContext.class);
        when(tracer.currentSpan()).thenReturn(span);
        when(span.context()).thenReturn(context);
        when(context.traceId()).thenReturn("micrometer-trace");
        when(context.spanId()).thenReturn("micrometer-span");

        HttpRequestLoggingFilter filter = new HttpRequestLoggingFilter(tracerProvider(tracer));
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/payment-gateway");
        request.addHeader("X-Request-ID", "valid-request");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, statusChain(200));

        assertThat(response.getHeader("X-Request-ID")).isEqualTo("valid-request");
    }

    private static FilterChain successfulChain() {
        return (request, response) -> ((MockHttpServletResponse) response).setStatus(200);
    }

    private static FilterChain statusChain(int status) {
        return (request, response) -> ((MockHttpServletResponse) response).setStatus(status);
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
