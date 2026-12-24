package travel_plan.feedback;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class FeedbackApplicationTest {

    @Test
    void applicationClassIsLoadable() {
        assertThat(FeedbackApplication.class).isNotNull();
    }
}
