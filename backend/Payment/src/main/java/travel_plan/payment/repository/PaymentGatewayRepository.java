package travel_plan.payment.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import travel_plan.payment.model.PaymentGateway;
import travel_plan.payment.model.enums.PaymentEnvironment;
import travel_plan.payment.model.enums.PaymentProvider;

import java.util.List;
import java.util.UUID;

public interface PaymentGatewayRepository
        extends JpaRepository<PaymentGateway, UUID> {

    List<PaymentGateway> findByProvider(PaymentProvider provider);

    boolean existsByProvider(PaymentProvider provider);

    List<PaymentGateway> findByEnvironmentAndEnabledTrue(PaymentEnvironment environment);

    boolean existsByProviderAndEnvironmentAndEnabledTrue(
            PaymentProvider provider, PaymentEnvironment environment);
}