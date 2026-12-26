package travel_plan.recommendation.config;

import org.apache.kafka.common.TopicPartition;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.util.backoff.FixedBackOff;

@Configuration
public class KafkaErrorHandlingConfig {

    private static final Logger log = LoggerFactory.getLogger(KafkaErrorHandlingConfig.class);

    @Bean
    public DefaultErrorHandler kafkaErrorHandler(
            KafkaTemplate<String, String> kafkaTemplate,
            @Value("${recommendation.travel-dlt-topic:travel-events-dlt}") String dltTopic,
            @Value("${recommendation.kafka-retry-interval-ms:1000}") long retryIntervalMs,
            @Value("${recommendation.kafka-retry-attempts:2}") long retryAttempts) {

        DeadLetterPublishingRecoverer recoverer = new DeadLetterPublishingRecoverer(
                kafkaTemplate,
                (record, exception) -> {
                    log.error("Publishing failed travel event to DLT {} "
                                    + "(sourceTopic={}, partition={}, offset={})",
                            dltTopic, record.topic(), record.partition(), record.offset(), exception);
                    return new TopicPartition(dltTopic, -1);
                });

        DefaultErrorHandler errorHandler = new DefaultErrorHandler(
                recoverer,
                new FixedBackOff(Math.max(0, retryIntervalMs), Math.max(0, retryAttempts)));
        // Malformed or unsupported events can never succeed on retry, so route
        // them directly to the DLT. Transient graph failures still retry first.
        errorHandler.addNotRetryableExceptions(IllegalArgumentException.class);
        return errorHandler;
    }
}
