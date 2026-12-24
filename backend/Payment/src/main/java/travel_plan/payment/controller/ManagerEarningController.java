package travel_plan.payment.controller;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.*;

import org.springframework.web.bind.annotation.*;
import lombok.RequiredArgsConstructor;
import travel_plan.payment.exception.ApiException;
import travel_plan.payment.model.ManagerEarning;
import travel_plan.payment.model.ManagerPayout;
import travel_plan.payment.model.enums.EarningStatus;
import travel_plan.payment.repository.ManagerEarningRepository;
import travel_plan.payment.repository.ManagerPayoutRepository;
import travel_plan.payment.service.PayoutService;

@RestController
@RequestMapping("/api/payments")
@RequiredArgsConstructor
public class ManagerEarningController {

    private final ManagerEarningRepository earningRepository;
    private final ManagerPayoutRepository payoutRepository;
    private final PayoutService payoutService;
    private final Clock clock;

    public record ManagerTotals(
            Map<String, BigDecimal> pending,
            Map<String, BigDecimal> available,
            Map<String, BigDecimal> processing,
            Map<String, BigDecimal> paid,
            List<ManagerEarning> earnings,
            List<ManagerPayout> payouts) {}

    @GetMapping("/earnings/me")
    public ManagerTotals myEarnings(
            @RequestHeader(name = "X-Authenticated-User-Id", required = false) String userId,
            @RequestHeader(name = "X-Authenticated-Role", required = false) String role) {
        if (userId == null || userId.isBlank()) throw ApiException.unauthorized("Authentication required");
        if (!"TRAVEL_MANAGER".equalsIgnoreCase(role) && !"ADMIN".equalsIgnoreCase(role)) {
            throw ApiException.forbidden("Travel manager access required");
        }
        LocalDate today = LocalDate.now(clock);
        var earnings = earningRepository.findByManagerIdOrderByCreatedAtDesc(userId);
        var payouts = payoutRepository.findByManagerIdOrderByCreatedAtDesc(userId);

        Map<String, BigDecimal> pending = new HashMap<>();
        Map<String, BigDecimal> available = new HashMap<>();
        Map<String, BigDecimal> processing = new HashMap<>();
        Map<String, BigDecimal> paid = new HashMap<>();

        for (ManagerEarning e : earnings) {
            if (e.getStatus() == EarningStatus.PENDING) {
                boolean ended = e.getTravelEndDate() != null && e.getTravelEndDate().isBefore(today);
                (ended ? available : pending).merge(e.getCurrency(), e.getNetAmount(), BigDecimal::add);
            } else if (e.getStatus() == EarningStatus.PROCESSING) {
                processing.merge(e.getCurrency(), e.getNetAmount(), BigDecimal::add);
            } else if (e.getStatus() == EarningStatus.PAID) {
                paid.merge(e.getCurrency(), e.getNetAmount(), BigDecimal::add);
            }
        }
        return new ManagerTotals(pending, available, processing, paid, earnings, payouts);
    }

    @PostMapping("/payouts/run")
    public void triggerPayouts(
            @RequestHeader(name = "X-Authenticated-Role", required = false) String role) {
        if (!"ADMIN".equalsIgnoreCase(role)) throw ApiException.forbidden("Admin access required");
        payoutService.runPayouts();
        payoutService.reconcilePayouts();
    }
}