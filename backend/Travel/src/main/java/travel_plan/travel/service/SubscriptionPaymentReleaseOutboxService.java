package travel_plan.travel.service;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import travel_plan.travel.model.SubscriptionPaymentReleaseOutboxEntry;
import travel_plan.travel.repository.SubscriptionPaymentReleaseOutboxRepository;

@Service
@RequiredArgsConstructor
@Slf4j
public class SubscriptionPaymentReleaseOutboxService {

    private static final Duration CLAIM_LEASE = Duration.ofMinutes(2);
    private final SubscriptionPaymentReleaseOutboxRepository repository;

    @Transactional(propagation = Propagation.MANDATORY)
    public void enqueue(UUID subscriptionId, String reason, Instant now) {
        repository.save(SubscriptionPaymentReleaseOutboxEntry.create(subscriptionId, reason, now));
    }

    @Transactional
    public List<ClaimedRelease> claimDue(Instant now) {
        return repository.lockDue(now).stream().map(entry -> {
            entry.setNextAttemptAt(now.plus(CLAIM_LEASE));
            entry.setAttempts(entry.getAttempts() + 1);
            return new ClaimedRelease(entry.getId(), entry.getSubscriptionId(), entry.getReason(), entry.getAttempts());
        }).toList();
    }

    @Transactional
    public void complete(UUID id) {
        repository.deleteById(id);
    }

    @Transactional
    public void retry(UUID id, int attempts, Instant now) {
        repository.findById(id).ifPresent(entry -> {
            long delaySeconds = Math.min(3600, 5L << Math.min(attempts - 1, 9));
            entry.setNextAttemptAt(now.plusSeconds(delaySeconds));
        });
    }

    public record ClaimedRelease(UUID id, UUID subscriptionId, String reason, int attempts) {}
}
