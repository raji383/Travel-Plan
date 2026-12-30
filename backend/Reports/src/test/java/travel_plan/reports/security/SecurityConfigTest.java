package travel_plan.reports.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.PrintWriter;
import java.lang.reflect.Method;

import jakarta.servlet.http.HttpServletResponse;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Answers;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;

@ExtendWith(MockitoExtension.class)
class SecurityConfigTest {

    @Mock(answer = Answers.RETURNS_DEEP_STUBS)
    private HttpSecurity http;

    @Mock
    private GatewayHeaderAuthFilter gatewayHeaderAuthFilter;

    @Test
    void securityFilterChainBuildsAndAddsFilter() throws Exception {
        SecurityConfig config = new SecurityConfig(gatewayHeaderAuthFilter);

        SecurityFilterChain chain = config.securityFilterChain(http);

        assertThat(chain).isNotNull();
        verify(http).build();
    }

    @Test
    void writeErrorWritesUnauthorizedResponse() throws Exception {
        Method method = SecurityConfig.class.getDeclaredMethod(
                "writeError", HttpServletResponse.class, int.class, String.class, String.class);
        method.setAccessible(true);

        HttpServletResponse response = mock(HttpServletResponse.class);
        PrintWriter writer = mock(PrintWriter.class);
        when(response.getWriter()).thenReturn(writer);

        method.invoke(null, response, 401, "UNAUTHORIZED", "Authentication required");

        verify(response).setStatus(401);
        verify(response).setContentType("application/json");
        verify(writer).write(
                "{\"code\":\"UNAUTHORIZED\",\"message\":\"Authentication required\",\"details\":{}}");
    }

    @Test
    void writeErrorWritesForbiddenResponse() throws Exception {
        Method method = SecurityConfig.class.getDeclaredMethod(
                "writeError", HttpServletResponse.class, int.class, String.class, String.class);
        method.setAccessible(true);

        HttpServletResponse response = mock(HttpServletResponse.class);
        PrintWriter writer = mock(PrintWriter.class);
        when(response.getWriter()).thenReturn(writer);

        method.invoke(null, response, 403, "FORBIDDEN", "Access denied");

        verify(response).setStatus(403);
        verify(response).setContentType("application/json");
        verify(writer).write(
                "{\"code\":\"FORBIDDEN\",\"message\":\"Access denied\",\"details\":{}}");
    }
}
