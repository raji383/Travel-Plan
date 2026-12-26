package travel_plan.payment.model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import org.hibernate.annotations.CreationTimestamp;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import travel_plan.payment.model.enums.EarningStatus;

@Entity
@Table(name = "manager_earning")
@Getter
@NoArgsConstructor
public class ManagerEarning {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;
    @Column(nullable = false, unique = true)
    private UUID paymentId;
    @Column(nullable = false)
    private UUID travelId;
    @Column(nullable = false)
    private String managerId;
    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal grossAmount;
    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal commission;
    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal netAmount;
    @Column(nullable = false, length = 3)
    private String currency;
    private LocalDate travelEndDate;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private EarningStatus status = EarningStatus.PENDING;
    private String payoutId;
    @CreationTimestamp
    private Instant createdAt;
    @Version
    private Long version;

    public static ManagerEarning from(Payment p, BigDecimal rate) {
        ManagerEarning e = new ManagerEarning();
        e.paymentId = p.getId();
        e.travelId = p.getTravelId();
        e.managerId = p.getManagerId();
        e.grossAmount = p.getAmount();
        e.commission = p.getAmount().multiply(rate).setScale(2, RoundingMode.HALF_UP);
        e.netAmount = e.grossAmount.subtract(e.commission);
        e.currency = p.getCurrency();
        e.travelEndDate = p.getTravelEndDate();
        return e;
    }

    public void reverse() {
        status = EarningStatus.REVERSED;
    }

    public void markProcessing(String payoutId) {
        if (status != EarningStatus.PENDING) {
            throw new IllegalStateException("Only PENDING earnings can be paid out");
        }
        this.status = EarningStatus.PROCESSING;
        this.payoutId = payoutId;
    }

    public void markPaid() {
        if (status != EarningStatus.PROCESSING) {
            throw new IllegalStateException("Only PROCESSING earnings can be marked PAID");
        }
        this.status = EarningStatus.PAID;
    }

    public void releaseToPending() {
        if (status == EarningStatus.PROCESSING) {
            this.status = EarningStatus.PENDING;
            this.payoutId = null;
        }
    }
}