package travel_plan.payment.exception;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

class ApiExceptionTest {

    @Test
    void factoryMethodsUseTheirExpectedStatuses() {
        assertStatus(ApiException.badRequest("bad"), HttpStatus.BAD_REQUEST);
        assertStatus(ApiException.tooMAnyRequest("slow down"), HttpStatus.TOO_MANY_REQUESTS);
        assertStatus(ApiException.unauthorized("login"), HttpStatus.UNAUTHORIZED);
        assertStatus(ApiException.forbidden("denied"), HttpStatus.FORBIDDEN);
        assertStatus(ApiException.notFound("missing"), HttpStatus.NOT_FOUND);
        assertStatus(ApiException.conflict("conflict"), HttpStatus.CONFLICT);
        assertStatus(ApiException.banned("locked"), HttpStatus.LOCKED);
    }

    private void assertStatus(ApiException exception, HttpStatus expectedStatus) {
        assertThat(exception.getStatus()).isEqualTo(expectedStatus);
        assertThat(exception.getCode()).isEqualTo(expectedStatus.name());
    }
}
