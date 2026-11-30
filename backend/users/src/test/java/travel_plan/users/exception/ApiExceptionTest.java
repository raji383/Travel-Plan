package travel_plan.users.exception;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

class ApiExceptionTest {

    private static void assertException(ApiException ex, HttpStatus status, String code) {
        assertThat(ex.getStatus()).isEqualTo(status);
        assertThat(ex.getCode()).isEqualTo(code);
        assertThat(ex.getMessage()).isEqualTo("message");
    }

    @Test
    void constructor_keepsStatusAndMessage() {
        ApiException ex = new ApiException(HttpStatus.I_AM_A_TEAPOT, "message");

        assertThat(ex.getStatus()).isEqualTo(HttpStatus.I_AM_A_TEAPOT);
        assertThat(ex.getCode()).isEqualTo("I_AM_A_TEAPOT");
        assertThat(ex).isInstanceOf(RuntimeException.class).hasMessage("message");
    }

    @Test
    void factories_mapToTheExpectedHttpStatus() {
        assertException(ApiException.badRequest("message"), HttpStatus.BAD_REQUEST, "BAD_REQUEST");
        assertException(ApiException.tooMAnyRequest("message"), HttpStatus.TOO_MANY_REQUESTS, "TOO_MANY_REQUESTS");
        assertException(ApiException.unauthorized("message"), HttpStatus.UNAUTHORIZED, "UNAUTHORIZED");
        assertException(ApiException.forbidden("message"), HttpStatus.FORBIDDEN, "FORBIDDEN");
        assertException(ApiException.notFound("message"), HttpStatus.NOT_FOUND, "NOT_FOUND");
        assertException(ApiException.conflict("message"), HttpStatus.CONFLICT, "CONFLICT");
        assertException(ApiException.banned("message"), HttpStatus.LOCKED, "LOCKED");
    }
}