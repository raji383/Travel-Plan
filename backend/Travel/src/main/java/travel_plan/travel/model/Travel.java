package travel_plan.travel.model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.Formula;
import org.hibernate.annotations.UpdateTimestamp;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import jakarta.persistence.Version;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import travel_plan.travel.exceptions.ApiException;
import travel_plan.travel.model.enums.TravelStatus;

@Entity
@Table(name = "travel")
@Getter
@Setter
@NoArgsConstructor
public class Travel {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false)
    private String title;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;

    @Column(name = "end_date", nullable = false)
    private LocalDate endDate;

    @Column(name = "base_price", nullable = false, precision = 12, scale = 2)
    private BigDecimal basePrice;

    @Column(nullable = false, length = 3)
    private String currency = "MAD";
    @DecimalMin("0.00")
    @DecimalMax("100.00")
    @Column(name = "discount_percent", nullable = false, precision = 5, scale = 2)
    private BigDecimal discountPercent = BigDecimal.ZERO;

    @Formula("round(base_price * (1 - round(discount_percent / 100.0, 4)), 2)")
    private BigDecimal finalPriceForSort;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TravelStatus status = TravelStatus.DRAFT;

    // id of the user in the user-service: no FK, different database
    @Column(name = "created_by")
    private String createdBy;
    @Column(name = "updated_by")
    private String updatedBy;

    @OneToMany(mappedBy = "travel", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("position ASC")
    private List<Destination> destinations = new ArrayList<>();

    @OneToMany(mappedBy = "travel", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("departureTime ASC")
    private List<Transportation> transportations = new ArrayList<>();

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private Instant updatedAt;

    // computed, not stored
    @Transient
    public long getDurationInDays() {
        return ChronoUnit.DAYS.between(startDate, endDate) + 1;
    }

    @Transient
    public BigDecimal getFinalPrice() {
        BigDecimal factor = BigDecimal.ONE.subtract(
                discountPercent.divide(BigDecimal.valueOf(100), 4, RoundingMode.HALF_UP));
        return basePrice.multiply(factor).setScale(2, RoundingMode.HALF_UP);
    }

    // Keep both sides of each relationship in sync.
    public void addDestination(Destination d) {
        destinations.add(d);
        d.setTravel(this);
    }

    public void removeDestination(Destination d) {
        destinations.remove(d);
        d.setTravel(null);
    }

    public void addTransportation(Transportation t) {
        transportations.add(t);
        t.setTravel(this);
    }

    public void removeTransportation(Transportation t) {
        transportations.remove(t);
        t.setTravel(null);
    }

    @Version
    private Long version;

    @Min(1)
    @Column(nullable = false)
    private int capacity = 1;

    public void assertEditable() {
        if (status != TravelStatus.DRAFT) {
            throw ApiException.badRequest("Travel can only be modified while in DRAFT status");
        }
    }

    public void assertSubscribable(LocalDate today) {
        if (status != TravelStatus.PUBLISHED) {
            throw ApiException.badRequest("Travel is not open for subscription");
        }
        if (today.isAfter(startDate.minusDays(Subscription.CUTOFF_DAYS))) {
            throw ApiException.badRequest("Subscriptions close 3 days before departure");
        }
    }

}
