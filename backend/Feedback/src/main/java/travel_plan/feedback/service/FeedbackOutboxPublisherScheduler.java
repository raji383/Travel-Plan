package travel_plan.feedback.service;

import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class FeedbackOutboxPublisherScheduler {

    private final FeedbackOutboxPublisher publisher;

    @Scheduled(fixedDelayString = "${feedback.kafka.poll-interval-ms:1000}",
            initialDelayString = "${feedback.kafka.initial-delay-ms:1000}")
    public void publishPending() {
        publisher.publishPending();
    }
}
