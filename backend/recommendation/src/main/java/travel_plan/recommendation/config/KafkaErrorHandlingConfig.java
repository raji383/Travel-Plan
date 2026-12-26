package travel_plan.recommendation.config;

import java.util.Map;

import org.apache.kafka.clients.consumer.ConsumerRecord;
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

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

@Configuration
public class KafkaErrorHandlingConfig {

    private static final Logger log = LoggerFactory.getLogger(KafkaErrorHandlingConfig.class);

    @Bean
    public DefaultErrorHandler kafkaErrorHandler(
            KafkaTemplate<String, String> kafkaTemplate,
            ObjectMapper objectMapper,
            @Value("${recommendation.travel-topic:travel-events}") String travelTopic,
            @Value("${recommendation.travel-dlt-topic:travel-events-dlt}") String travelDltTopic,
            @Value("${recommendation.subscription-topic:subscription-events}") String subscriptionTopic,
            @Value("${recommendation.subscription-dlt-topic:subscription-events-dlt}") String subscriptionDltTopic,
            @Value("${recommendation.feedback-topic:feedback-events}") String feedbackTopic,
            @Value("${recommendation.feedback-dlt-topic:feedback-events-dlt}") String feedbackDltTopic,
            @Value("${recommendation.kafka-retry-interval-ms:1000}") long retryIntervalMs,
            @Value("${recommendation.kafka-retry-attempts:2}") long retryAttempts) {

        Map<String, String> dltTopics = Map.of(
                travelTopic, travelDltTopic,
                subscriptionTopic, subscriptionDltTopic,
                feedbackTopic, feedbackDltTopic);

        DeadLetterPublishingRecoverer recoverer = new DeadLetterPublishingRecoverer(
                kafkaTemplate,
                (record, exception) -> {
                    String sourceTopic = record.topic();
                    String dltTopic = dltTopics.get(sourceTopic);
                    if (dltTopic == null || dltTopic.isBlank()) {
                        dltTopic = sourceTopic + "-dlt";
                        log.warn("No configured DLT mapping for source topic {}; using {}", sourceTopic, dltTopic);
                    }
                    log.error("Routing failed event to DLT {} "
                                    + "(eventId={}, sourceTopic={}, partition={}, offset={}, aggregateId={}, "
                                    + "exception={})",
                            dltTopic,
                            extractField(objectMapper, record, "eventId"),
                            sourceTopic,
                            record.partition(),
                            record.offset(),
                            extractAggregateId(objectMapper, record),
                            exception.getClass().getSimpleName(),
                            exception);
                    return new TopicPartition(dltTopic, -1);
                });

        DefaultErrorHandler errorHandler = new DefaultErrorHandler(
                recoverer,
                new FixedBackOff(Math.max(0, retryIntervalMs), Math.max(0, retryAttempts)));
        // Malformed, unsupported, or otherwise invalid events can never succeed
        // on retry, so they go directly to the source-aware DLT. Transient graph
        // failures still retry before DLT recovery.
        errorHandler.addNotRetryableExceptions(IllegalArgumentException.class);
        return errorHandler;
    }

    public DefaultErrorHandler kafkaErrorHandler(
            KafkaTemplate<String, String> kafkaTemplate,
            String travelDltTopic,
            long retryIntervalMs,
            long retryAttempts) {
        return kafkaErrorHandler(
                kafkaTemplate,
                new ObjectMapper(),
                "travel-events", travelDltTopic,
                "subscription-events", "subscription-events-dlt",
                "feedback-events", "feedback-events-dlt",
                retryIntervalMs, retryAttempts);
    }

    private static String extractAggregateId(ObjectMapper objectMapper, ConsumerRecord<?, ?> record) {
        for (String field : new String[] {"travelId", "subscriptionId", "feedbackId"}) {
            String value = extractField(objectMapper, record, field);
            if (value != null && !value.isBlank()) {
                return value;
            }
        }
        Object key = record.key();
        return key == null ? null : key.toString();
    }

    private static String extractField(ObjectMapper objectMapper, ConsumerRecord<?, ?> record, String field) {
        Object value = record.value();
        if (!(value instanceof String payload) || payload.isBlank()) {
            return null;
        }
        try {
            JsonNode root = objectMapper.readTree(payload);
            JsonNode node = root.path(field);
            return node.isMissingNode() || node.isNull() ? null : node.asText();
        } catch (Exception ignored) {
            return null;
        }
    }
}
