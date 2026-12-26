package travel_plan.feedback.dto.request;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;

import org.junit.jupiter.api.Test;

import jakarta.validation.Validation;
import jakarta.validation.Validator;

class CreateFeedbackRequestTest {

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    @Test
    void acceptsValidRequest() {
        var request = new CreateFeedbackRequest(UUID.randomUUID(), 5, "Great trip");

        assertThat(validator.validate(request)).isEmpty();
    }

    @Test
    void rejectsBlankOrMissingComment() {
        var blank = new CreateFeedbackRequest(UUID.randomUUID(), 5, "   ");
        var missing = new CreateFeedbackRequest(UUID.randomUUID(), 5, null);

        assertThat(validator.validate(blank))
                .anyMatch(violation -> violation.getPropertyPath().toString().equals("comment"));
        assertThat(validator.validate(missing))
                .anyMatch(violation -> violation.getPropertyPath().toString().equals("comment"));
    }

    @Test
    void rejectsCommentLongerThanTwoThousandCharacters() {
        var request = new CreateFeedbackRequest(UUID.randomUUID(), 5, "a".repeat(2001));

        assertThat(validator.validate(request))
                .anyMatch(violation -> violation.getPropertyPath().toString().equals("comment"));
    }

    @Test
    void rejectsRatingOutsideOneToFive() {
        var tooLow = new CreateFeedbackRequest(UUID.randomUUID(), 0, "Trip");
        var tooHigh = new CreateFeedbackRequest(UUID.randomUUID(), 6, "Trip");

        assertThat(validator.validate(tooLow)).isNotEmpty();
        assertThat(validator.validate(tooHigh)).isNotEmpty();
    }
}
