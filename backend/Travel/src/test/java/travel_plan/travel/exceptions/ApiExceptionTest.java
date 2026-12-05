package travel_plan.travel.exceptions;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

class ApiExceptionTest {

    @Test
    void factoryMethodsExposeTheirHttpStatusAndStatusCode() {
        assertException(ApiException.internalServerError("error"), HttpStatus.INTERNAL_SERVER_ERROR);
        assertException(ApiException.badRequest("bad"), HttpStatus.BAD_REQUEST);
        assertException(ApiException.unauthorized("auth"), HttpStatus.UNAUTHORIZED);
        assertException(ApiException.forbidden("forbidden"), HttpStatus.FORBIDDEN);
        assertException(ApiException.notFound("missing"), HttpStatus.NOT_FOUND);
        assertException(ApiException.conflict("conflict"), HttpStatus.CONFLICT);
        assertException(ApiException.banned("locked"), HttpStatus.LOCKED);
        assertException(ApiException.serviceUnavailable("offline"), HttpStatus.SERVICE_UNAVAILABLE);
    }

    private void assertException(ApiException exception, HttpStatus expectedStatus) {
        assertThat(exception.getStatus()).isEqualTo(expectedStatus);
        assertThat(exception.getCode()).isEqualTo(expectedStatus.name());
    }
}
