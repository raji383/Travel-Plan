package travel_plan.payment.service;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.client.RestClientResponseException;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import travel_plan.payment.client.PayPalClient;
import travel_plan.payment.model.ManagerEarning;
import travel_plan.payment.model.ManagerPayout;
import travel_plan.payment.model.enums.EarningStatus;
import travel_plan.payment.model.enums.PayoutStatus;
import travel_plan.payment.repository.ManagerEarningRepository;
import travel_plan.payment.repository.ManagerPayoutRepository;
import travel_plan.payment.service.client.UserClient;

@Service
@RequiredArgsConstructor
@Slf4j
public class PayoutService {

    private record ManagerCurrencyKey(String managerId, String currency) {}

    private final ManagerEarningRepository earningRepository;
    private final ManagerPayoutRepository payoutRepository;
    private final UserClient userClient;
    private final PayPalClient payPalClient;
    private final TransactionTemplate tx;
    private final Clock clock;

    @Value("${payments.payouts-enabled:true}")
    private boolean payoutsEnabled;

    @Value("${payments.max-payout-attempts:10}")
    private int maxAttempts;

    /** Creates one payout per (managerId, currency) for ended travels and submits it to PayPal. */
    public void runPayouts() {
        if (!payoutsEnabled) return;

        LocalDate today = LocalDate.now(clock);
        List<ManagerEarning> eligible = earningRepository
                .findByStatusAndTravelEndDateBefore(EarningStatus.PENDING, today);

        Map<ManagerCurrencyKey, List<ManagerEarning>> grouped = eligible.stream()
                .collect(Collectors.groupingBy(e -> new ManagerCurrencyKey(e.getManagerId(), e.getCurrency())));

        grouped.forEach((key, group) -> {
            Optional<String> emailOpt;
            try {
                emailOpt = userClient.getPaypalEmail(key.managerId());
            } catch (RuntimeException e) {
                log.warn("Could not fetch PayPal email for manager {}: {}", key.managerId(), e.getMessage());
                return;
            }
            if (emailOpt.isEmpty()) {
                return; // stays PENDING until manager sets a PayPal email
            }

            List<UUID> earningIds = group.stream().map(ManagerEarning::getId).toList();
            ManagerPayout claimed = claimGroup(key, emailOpt.get(), earningIds);
            if (claimed != null) {
                submit(claimed);
            }
        });
    }

    /** Retries SENDING payouts (same sender_batch_id) and polls PROCESSING payouts. */
    public void reconcilePayouts() {
        if (!payoutsEnabled) return;

        var retryBefore = clock.instant().minusSeconds(120);
        payoutRepository.findByStatusAndUpdatedAtBefore(PayoutStatus.SENDING, retryBefore)
                .stream()
                .filter(p -> p.getAttempts() < maxAttempts)
                .forEach(this::submit);

        payoutRepository.findByStatus(PayoutStatus.PROCESSING)
                .forEach(this::pollStatus);
    }

    private ManagerPayout claimGroup(ManagerCurrencyKey key, String paypalEmail, List<UUID> earningIds) {
        try {
            return tx.execute(status -> {
                List<ManagerEarning> fresh = earningRepository.findAllById(earningIds).stream()
                        .filter(e -> e.getStatus() == EarningStatus.PENDING)
                        .toList();
                if (fresh.isEmpty()) return null;

                BigDecimal total = fresh.stream()
                        .map(ManagerEarning::getNetAmount)
                        .reduce(BigDecimal.ZERO, BigDecimal::add);
                if (total.signum() <= 0) return null;

                ManagerPayout payout = payoutRepository.saveAndFlush(
                        ManagerPayout.create(key.managerId(), paypalEmail, total, key.currency()));
                String payoutId = payout.getId().toString();
                fresh.forEach(e -> e.markProcessing(payoutId));
                earningRepository.saveAll(fresh);
                return payout;
            });
        } catch (OptimisticLockingFailureException e) {
            log.info("Skipping payout claim for manager {} (claimed by another instance)", key.managerId());
            return null;
        }
    }

    private void submit(ManagerPayout payout) {
        try {
            var res = payPalClient.createPayout(
                    payout.getSenderBatchId(),
                    payout.getPaypalEmail(),
                    payout.getAmount(),
                    payout.getCurrency(),
                    payout.getId().toString());
            tx.executeWithoutResult(status -> {
                ManagerPayout p = payoutRepository.findById(payout.getId()).orElseThrow();
                p.markSubmitted(res.batchHeader().payoutBatchId());
                payoutRepository.save(p);
            });
        } catch (RestClientResponseException e) {
            String body = e.getResponseBodyAsString();
            String lower = body.toLowerCase(Locale.ROOT);
            boolean duplicateBatch = lower.contains("duplicate") || lower.contains("already");
            if (e.getStatusCode().is4xxClientError() && !duplicateBatch) {
                log.warn("PayPal rejected payout {}: {}", payout.getId(), body);
                failAndRelease(payout.getId(), "PayPal rejected the payout");
            } else {
                // 5xx or duplicate sender_batch_id: keep earnings locked and retry/reconcile safely
                log.error("Payout {} submission needs retry or review: {}", payout.getId(), body);
                tx.executeWithoutResult(status -> {
                    ManagerPayout p = payoutRepository.findById(payout.getId()).orElseThrow();
                    p.recordAttemptFailure(duplicateBatch ? "Duplicate sender_batch_id; verify in PayPal" : "Provider error");
                    payoutRepository.save(p);
                });
            }
        } catch (RuntimeException e) {
            log.warn("Could not reach PayPal for payout {}, will retry with same sender_batch_id", payout.getId(), e);
            tx.executeWithoutResult(status -> {
                ManagerPayout p = payoutRepository.findById(payout.getId()).orElseThrow();
                p.recordAttemptFailure("Provider unreachable");
                payoutRepository.save(p);
            });
        }
    }

    private void pollStatus(ManagerPayout payout) {
        if (payout.getPaypalBatchId() == null) return;
        try {
            var details = payPalClient.getPayoutBatch(payout.getPaypalBatchId());
            if (details == null || details.batchHeader() == null) return;

            String itemStatus = (details.items() != null && !details.items().isEmpty())
                    ? details.items().get(0).transactionStatus()
                    : null;
            String batchStatus = details.batchHeader().batchStatus();
            String effective = itemStatus != null ? itemStatus : batchStatus;
            if (effective == null) return;

            switch (effective.toUpperCase(Locale.ROOT)) {
                case "SUCCESS" -> markPaid(payout.getId());
                case "FAILED", "DENIED", "CANCELED", "RETURNED", "BLOCKED", "REFUNDED", "REVERSED" ->
                        failAndRelease(payout.getId(), "PayPal status: " + effective);
                // PENDING, PROCESSING, ONHOLD, UNCLAIMED: keep waiting (never re-pay an unclaimed payout)
                default -> log.debug("Payout {} still in status {}", payout.getId(), effective);
            }
        } catch (RuntimeException e) {
            log.warn("Failed to poll payout {} (batch {}): {}",
                    payout.getId(), payout.getPaypalBatchId(), e.getMessage());
        }
    }

    private void markPaid(UUID payoutId) {
        tx.executeWithoutResult(status -> {
            ManagerPayout p = payoutRepository.findById(payoutId).orElseThrow();
            p.markPaid(clock.instant());
            payoutRepository.save(p);
            var earnings = earningRepository.findByPayoutId(payoutId.toString());
            earnings.forEach(ManagerEarning::markPaid);
            earningRepository.saveAll(earnings);
        });
    }

    private void failAndRelease(UUID payoutId, String reason) {
        tx.executeWithoutResult(status -> {
            ManagerPayout p = payoutRepository.findById(payoutId).orElseThrow();
            p.markFailed(reason);
            payoutRepository.save(p);
            var earnings = earningRepository.findByPayoutId(payoutId.toString());
            earnings.forEach(ManagerEarning::releaseToPending);
            earningRepository.saveAll(earnings);
        });
    }
}