package travel_plan.travel.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import io.micrometer.tracing.Span;
import io.micrometer.tracing.TraceContext;
import io.micrometer.tracing.Tracer;
import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class HttpRequestLoggingFilterTest {
    @Test
    void coversSuccessActuatorAndInvalidRequestIdPaths() throws Exception {
        HttpRequestLoggingFilter filter = new HttpRequestLoggingFilter(emptyTracerProvider());
        assertThat(filter.shouldNotFilter(new MockHttpServletRequest("GET", "/actuator/health"))).isTrue();

        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/travel");
        request.addHeader("X-Request-ID", "invalid id");
        MockHttpServletResponse response = new MockHttpServletResponse();
        filter.doFilter(request, response, statusChain(200));
        assertThat(response.getHeader("X-Request-ID")).matches("[A-Fa-f0-9-]{36}");
    }

    @Test
    void coversB3AndServerErrorPaths() throws Exception {
        HttpRequestLoggingFilter filter = new HttpRequestLoggingFilter(emptyTracerProvider());
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/travel");
        request.addHeader("X-Request-ID", "request-123");
        request.addHeader("X-B3-TraceId", "ABCDEF0123456789");
        MockHttpServletResponse response = new MockHttpServletResponse();
        filter.doFilter(request, response, statusChain(500));
        assertThat(response.getHeader("X-Request-ID")).isEqualTo("request-123");
    }

    @Test
    void coversTraceparentAndClientErrorPaths() throws Exception {
        HttpRequestLoggingFilter filter = new HttpRequestLoggingFilter(emptyTracerProvider());
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/travel/missing");
        request.addHeader("traceparent", "00-0123456789abcdef0123456789abcdef-0123456789abcdef-01");
        MockHttpServletResponse response = new MockHttpServletResponse();
        filter.doFilter(request, response, statusChain(404));
        assertThat(response.getHeader("X-Request-ID")).isNotBlank();
    }

    @Test
    void coversMicrometerTraceContext() throws Exception {
        Tracer tracer = mock(Tracer.class);
        Span span = mock(Span.class);
        TraceContext context = mock(TraceContext.class);
        when(tracer.currentSpan()).thenReturn(span);
        when(span.context()).thenReturn(context);
        when(context.traceId()).thenReturn("trace");
        when(context.spanId()).thenReturn("span");
        HttpRequestLoggingFilter filter = new HttpRequestLoggingFilter(tracerProvider(tracer));
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/travel");
        MockHttpServletResponse response = new MockHttpServletResponse();
        filter.doFilter(request, response, statusChain(200));
        assertThat(response.getHeader("X-Request-ID")).isNotBlank();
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
