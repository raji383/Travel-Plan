package travel_plan.payment.controller;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import lombok.RequiredArgsConstructor;
import travel_plan.payment.exception.ApiException;
import travel_plan.payment.model.ManagerEarning;
import travel_plan.payment.model.ManagerPayout;
import travel_plan.payment.model.Payment;
import travel_plan.payment.repository.ManagerEarningRepository;
import travel_plan.payment.repository.ManagerPayoutRepository;
import travel_plan.payment.repository.PaymentRepository;

@RestController
@RequestMapping("/api/payments/admin")
@RequiredArgsConstructor
public class AdminPaymentOverviewController {

    private final PaymentRepository paymentRepository;
    private final ManagerEarningRepository earningRepository;
    private final ManagerPayoutRepository payoutRepository;

    public record TransactionSummary(
            String id, String travelId, BigDecimal amount, String currency,
            String status, Instant createdAt, Instant completedAt, Instant refundedAt) {}

    public record EarningSummary(
            String id, String managerId, String travelId, BigDecimal grossAmount,
            BigDecimal commission, BigDecimal netAmount, String currency,
            String status, Instant createdAt) {}

    public record PayoutSummary(
            String id, String managerId, BigDecimal amount, String currency,
            String status, Instant createdAt, Instant paidAt) {}

    public record AdminPaymentOverview(
            List<TransactionSummary> transactions,
            List<EarningSummary> earnings,
            List<PayoutSummary> payouts) {}

    @GetMapping("/overview")
    public AdminPaymentOverview overview(
            @RequestHeader(name = "X-Authenticated-Role", required = false) String role) {
        if (!"ADMIN".equalsIgnoreCase(role)) {
            throw ApiException.forbidden("Admin access required");
        }

        List<TransactionSummary> transactions = paymentRepository.findAll().stream()
                .map(AdminPaymentOverviewController::transactionSummary)
                .toList();
        List<EarningSummary> earnings = earningRepository.findAll().stream()
                .map(AdminPaymentOverviewController::earningSummary)
                .toList();
        List<PayoutSummary> payouts = payoutRepository.findAll().stream()
                .map(AdminPaymentOverviewController::payoutSummary)
                .toList();
        return new AdminPaymentOverview(transactions, earnings, payouts);
    }

    private static TransactionSummary transactionSummary(Payment payment) {
        return new TransactionSummary(payment.getId().toString(), payment.getTravelId().toString(),
                payment.getAmount(), payment.getCurrency(), payment.getStatus().name(),
                payment.getCreatedAt(), payment.getCompletedAt(), payment.getRefundedAt());
    }

    private static EarningSummary earningSummary(ManagerEarning earning) {
        return new EarningSummary(earning.getId().toString(), earning.getManagerId(),
                earning.getTravelId().toString(), earning.getGrossAmount(), earning.getCommission(),
                earning.getNetAmount(), earning.getCurrency(), earning.getStatus().name(),
                earning.getCreatedAt());
    }

    private static PayoutSummary payoutSummary(ManagerPayout payout) {
        return new PayoutSummary(payout.getId().toString(), payout.getManagerId(), payout.getAmount(),
                payout.getCurrency(), payout.getStatus().name(), payout.getCreatedAt(), payout.getPaidAt());
    }
}
