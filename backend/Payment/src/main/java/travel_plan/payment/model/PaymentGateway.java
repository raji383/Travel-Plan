package travel_plan.payment.model;


import jakarta.persistence.*;
import lombok.Data;
import travel_plan.payment.model.enums.PaymentEnvironment;
import travel_plan.payment.model.enums.PaymentProvider;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "payment_gateways")
@Data 
public class PaymentGateway {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private PaymentProvider provider;

    @Column(nullable = false)
    private String displayName;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private PaymentEnvironment environment;

    @Column(nullable = false)
    private boolean enabled = false;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        createdAt = now;
        updatedAt = now;
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}