package travel_plan.travel.search.service;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
import travel_plan.travel.search.model.TravelIndexOutboxEntry;
import travel_plan.travel.search.repository.TravelIndexOutboxRepository;

@Service
@RequiredArgsConstructor
public class TravelIndexOutboxClaimService {

    private static final Duration CLAIM_LEASE = Duration.ofMinutes(5);

    private final TravelIndexOutboxRepository outboxRepository;

    @Transactional
    public List<ClaimedOperation> claimPending() {
        Instant now = Instant.now();
        List<TravelIndexOutboxEntry> entries = outboxRepository.lockClaimable(now);
        Instant leaseUntil = now.plus(CLAIM_LEASE);

        return entries.stream()
                .map(entry -> {
                    UUID claimToken = UUID.randomUUID();
                    entry.claim(claimToken, leaseUntil);
                    return new ClaimedOperation(
                            entry.getId(),
                            entry.getTravelId(),
                            entry.getOperation(),
                            entry.getAttempts(),
                            claimToken);
                })
                .toList();
    }

    @Transactional
    public boolean renew(ClaimedOperation operation) {
        return outboxRepository.renewClaim(
                operation.id(), operation.claimToken(), Instant.now().plus(CLAIM_LEASE)) == 1;
    }

    @Transactional
    public boolean complete(ClaimedOperation operation) {
        return outboxRepository.deleteClaimed(operation.id(), operation.claimToken()) == 1;
    }

    @Transactional
    public boolean recordFailure(ClaimedOperation operation, Exception exception) {
        int nextAttempt = operation.attempts() + 1;
        long retrySeconds = Math.min(300, 1L << Math.min(nextAttempt, 8));
        String message = exception.getMessage() == null
                ? exception.getClass().getSimpleName()
                : exception.getMessage();
        String boundedMessage = message.substring(0, Math.min(message.length(), 2000));
        return outboxRepository.recordClaimFailure(
                operation.id(),
                operation.claimToken(),
                Instant.now().plusSeconds(retrySeconds),
                boundedMessage) == 1;
    }

    public record ClaimedOperation(
            UUID id,
            UUID travelId,
            TravelIndexOutboxEntry.Operation operation,
            int attempts,
            UUID claimToken) {
    }
}
