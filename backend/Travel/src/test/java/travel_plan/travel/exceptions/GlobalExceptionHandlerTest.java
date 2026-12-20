package travel_plan.travel.exceptions;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.FieldError;

class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    void mapsSpringSecurityAccessDeniedExceptionToForbidden() {
        var response = handler.handleDenied(new AccessDeniedException("denied"));

        assertEquals(HttpStatus.FORBIDDEN, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals("FORBIDDEN", response.getBody().code());
    }

    @Test
    void mapsFileAccessDeniedExceptionToForbidden() {
        var response = handler.handleDenied(new java.nio.file.AccessDeniedException("file"));

        assertEquals(HttpStatus.FORBIDDEN, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals("FORBIDDEN", response.getBody().code());
    }

    @Test
    void mapsApplicationAndPersistenceErrorsToExpectedStatuses() {
        assertEquals(HttpStatus.BAD_REQUEST,
                handler.handleApi(travel_plan.travel.exceptions.ApiException.badRequest("bad")).getStatusCode());
        assertEquals(HttpStatus.BAD_REQUEST,
                handler.handleBadRequest(new IllegalArgumentException("bad")).getStatusCode());
        assertEquals(HttpStatus.CONFLICT,
                handler.handleLock(new OptimisticLockingFailureException("stale")).getStatusCode());
        assertEquals(HttpStatus.CONFLICT,
                handler.handleDuplicate(new DataIntegrityViolationException("duplicate")).getStatusCode());
        assertEquals(HttpStatus.METHOD_NOT_ALLOWED,
                handler.handleMethod(new HttpRequestMethodNotSupportedException("PATCH")).getStatusCode());
        assertEquals(HttpStatus.UNSUPPORTED_MEDIA_TYPE,
                handler.handleMedia(new HttpMediaTypeNotSupportedException("unsupported"))
                        .getStatusCode());
        assertEquals(HttpStatus.INTERNAL_SERVER_ERROR,
                handler.handleOther(new IllegalStateException("unexpected")).getStatusCode());
    }

    @Test
    void malformedRequestErrorsReturnGenericBadRequestWithoutExposingExceptionDetails() {
        var response = handler.handleBadRequest(new IllegalArgumentException("sensitive request value"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody().code()).isEqualTo("BAD_REQUEST");
        assertThat(response.getBody().message()).isEqualTo("Malformed or incomplete request");
        assertThat(response.getBody().message()).doesNotContain("sensitive request value");
    }

    @Test
    void validationErrorsIncludeFieldMessages() {
        BeanPropertyBindingResult bindingResult = new BeanPropertyBindingResult(new Object(), "request");
        bindingResult.addError(new FieldError("request", "title", "must not be blank"));
        MethodArgumentNotValidException exception = new MethodArgumentNotValidException(null, bindingResult);

        var response = handler.handleValidation(exception);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody().code()).isEqualTo("VALIDATION_FAILED");
        assertThat(response.getBody().details()).containsEntry("title", "must not be blank");
    }
}
