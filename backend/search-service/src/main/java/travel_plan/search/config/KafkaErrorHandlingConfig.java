package travel_plan.search.config;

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
            @Value("${search.index-topic:travel-index-events}") String indexTopic,
            @Value("${search.index-dlt-topic:travel-index-events-dlt}") String indexDltTopic,
            @Value("${search.kafka-retry-interval-ms:1000}") long retryIntervalMs,
            @Value("${search.kafka-retry-attempts:2}") long retryAttempts) {
        DeadLetterPublishingRecoverer recoverer = new DeadLetterPublishingRecoverer(
                kafkaTemplate,
                (record, exception) -> {
                    String sourceTopic = record.topic();
                    String dltTopic = indexTopic.equals(sourceTopic) && indexDltTopic != null && !indexDltTopic.isBlank()
                            ? indexDltTopic : sourceTopic + "-dlt";
                    log.error("Routing failed search indexing event to DLT {} "
                                    + "(sourceTopic={}, partition={}, offset={}, key={}, exception={})",
                            dltTopic, sourceTopic, record.partition(), record.offset(),
                            record.key(), exception.getClass().getSimpleName(), exception);
                    return new TopicPartition(dltTopic, -1);
                });
        DefaultErrorHandler errorHandler = new DefaultErrorHandler(
                recoverer,
                new FixedBackOff(Math.max(0, retryIntervalMs), Math.max(0, retryAttempts)));
        errorHandler.addNotRetryableExceptions(IllegalArgumentException.class);
        return errorHandler;
    }
}
