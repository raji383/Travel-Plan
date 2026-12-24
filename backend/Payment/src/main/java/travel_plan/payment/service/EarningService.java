package travel_plan.payment.service;

import java.math.BigDecimal;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import travel_plan.payment.model.ManagerEarning;
import travel_plan.payment.model.Payment;
import travel_plan.payment.model.enums.EarningStatus;
import travel_plan.payment.model.enums.PaymentStatus;
import travel_plan.payment.repository.ManagerEarningRepository;

@Service
@RequiredArgsConstructor
@Slf4j
public class EarningService {
    private final ManagerEarningRepository repository;

    @Value("${payments.commission-rate:0}")
    private BigDecimal commissionRate;

    public void record(Payment p) {
        if (p.getStatus() != PaymentStatus.SUCCEEDED || p.getManagerId() == null
                || repository.findByPaymentId(p.getId()).isPresent()) {
            return;
        }
        repository.save(ManagerEarning.from(p, commissionRate));
    }

    @Transactional
    public void reverse(UUID paymentId) {
        repository.findByPaymentId(paymentId).ifPresent(e -> {
            if (e.getStatus() == EarningStatus.PENDING) {
                e.reverse();
            } else if (e.getStatus() != EarningStatus.REVERSED) {
                log.error("Refund of payment {} after its payout started", paymentId);
            }
        });
    }
}