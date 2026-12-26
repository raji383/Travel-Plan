package travel_plan.recommendation.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import org.junit.jupiter.api.Test;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.DefaultErrorHandler;

class KafkaErrorHandlingConfigTest {

    @Test
    void createsRetryingErrorHandlerWithDeadLetterRecoverer() {
        KafkaErrorHandlingConfig config = new KafkaErrorHandlingConfig();

        DefaultErrorHandler handler = config.kafkaErrorHandler(
                mock(KafkaTemplate.class), "travel-events-dlt", 1000L, 2L);

        assertThat(handler).isNotNull();
    }
}
