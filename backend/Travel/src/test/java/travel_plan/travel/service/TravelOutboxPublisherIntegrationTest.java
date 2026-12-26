package travel_plan.travel.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;

import travel_plan.travel.model.OutboxEvent;
import travel_plan.travel.model.enums.OutboxStatus;
import travel_plan.travel.repository.OutboxEventRepository;

@SpringBootTest(properties = {
        "INTERNAL_TOKEN=test-internal-token",
        "travel.payment-release-outbox.enabled=false",
        "travel.recommendation-outbox.enabled=false",
        "travel.recommendation-outbox.backfill-enabled=false"
})
class TravelOutboxPublisherIntegrationTest {

    @Autowired
    private OutboxEventRepository outboxEventRepository;
    @Autowired
    private TravelOutboxPublisher publisher;

    @MockBean
    private KafkaTemplate<String, String> kafkaTemplate;

    @BeforeEach
    void clean() {
        outboxEventRepository.deleteAll();
    }

    @Test
    @SuppressWarnings("unchecked")
    void publishesCommittedOutboxEventAndMarksItPublished() {
        OutboxEvent event = OutboxEvent.pending(
                UUID.randomUUID(),
                UUID.randomUUID(),
                OutboxEvent.EVENT_TYPE_UPSERTED,
                "{\"eventType\":\"TRAVEL_UPSERTED\"}",
                Instant.now());
        outboxEventRepository.saveAndFlush(event);
        when(kafkaTemplate.send(
                eq("travel-events"),
                eq(event.getAggregateId().toString()),
                eq(event.getPayload())))
                .thenReturn(CompletableFuture.completedFuture(mock(SendResult.class)));

        int published = publisher.publishPending();

        assertThat(published).isEqualTo(1);
        OutboxEvent reloaded = outboxEventRepository.findById(event.getId()).orElseThrow();
        assertThat(reloaded.getStatus()).isEqualTo(OutboxStatus.PUBLISHED);
        assertThat(reloaded.getPublishedAt()).isNotNull();
        verify(kafkaTemplate).send(
                "travel-events",
                event.getAggregateId().toString(),
                event.getPayload());
    }

    @Test
    @SuppressWarnings("unchecked")
    void failedPublishLeavesEventPendingAndRetrySucceeds() {
        OutboxEvent event = OutboxEvent.pending(
                UUID.randomUUID(),
                UUID.randomUUID(),
                OutboxEvent.EVENT_TYPE_UPSERTED,
                "{\"eventType\":\"TRAVEL_UPSERTED\"}",
                Instant.now());
        outboxEventRepository.saveAndFlush(event);
        when(kafkaTemplate.send(
                eq("travel-events"),
                eq(event.getAggregateId().toString()),
                eq(event.getPayload())))
                .thenReturn(
                        CompletableFuture.failedFuture(new RuntimeException("broker down")),
                        CompletableFuture.completedFuture(mock(SendResult.class)));

        int firstAttempt = publisher.publishPending();

        assertThat(firstAttempt).isZero();
        OutboxEvent failed = outboxEventRepository.findById(event.getId()).orElseThrow();
        assertThat(failed.getStatus()).isEqualTo(OutboxStatus.PENDING);
        assertThat(failed.getAttempts()).isEqualTo(1);
        assertThat(failed.getLastError()).contains("broker down");
        assertThat(failed.getNextAttemptAt()).isNotNull();
        assertThat(failed.getPublishedAt()).isNull();

        failed.setNextAttemptAt(Instant.now().minusSeconds(5));
        outboxEventRepository.saveAndFlush(failed);

        int retry = publisher.publishPending();

        assertThat(retry).isEqualTo(1);
        OutboxEvent published = outboxEventRepository.findById(event.getId()).orElseThrow();
        assertThat(published.getStatus()).isEqualTo(OutboxStatus.PUBLISHED);
        assertThat(published.getAttempts()).isEqualTo(1);
        assertThat(published.getPublishedAt()).isNotNull();
        assertThat(published.getLastError()).isNull();
    }
}
