package travel_plan.payment;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import travel_plan.payment.model.PaymentGateway;
import travel_plan.payment.model.Payment;
import travel_plan.payment.model.enums.PaymentEnvironment;
import travel_plan.payment.model.enums.PaymentMethod;
import travel_plan.payment.model.enums.PaymentProvider;
import travel_plan.payment.model.enums.PaymentStatus;
import travel_plan.payment.repository.PaymentGatewayRepository;
import travel_plan.payment.repository.PaymentRepository;

@SpringBootTest
class PaymentApplicationTests {

	@Autowired
	private PaymentGatewayRepository repository;

	@Autowired
	private PaymentRepository paymentRepository;

	@BeforeEach
	void clearGateways() {
		repository.deleteAll();
		paymentRepository.deleteAll();
	}

	@Test
	void contextLoads() {
	}

	@Test
	void persistsAndUpdatesGatewayTimestamps() {
		PaymentGateway gateway = new PaymentGateway();
		gateway.setProvider(PaymentProvider.CARD);
		gateway.setDisplayName("PayPal Gateway");
		gateway.setEnvironment(PaymentEnvironment.SANDBOX);

		PaymentGateway saved = repository.saveAndFlush(gateway);
		LocalDateTime createdAt = saved.getCreatedAt();
		LocalDateTime firstUpdatedAt = saved.getUpdatedAt();

		assertThat(saved.getId()).isNotNull();
		assertThat(createdAt).isNotNull();
		assertThat(firstUpdatedAt).isEqualTo(createdAt);

		saved.setDisplayName("PayPal Gateway test");
		PaymentGateway updated = repository.saveAndFlush(saved);

		assertThat(updated.getUpdatedAt()).isAfterOrEqualTo(firstUpdatedAt);
	}

	@Test
	void groupsOnlyCapturedPaymentsByTravelerAndIncludesRefundedPayments() {
		paymentRepository.saveAllAndFlush(List.of(
				payment("traveler-1", PaymentMethod.CARD, PaymentStatus.SUCCEEDED,
						"capture-card-1", "2026-01-01T10:00:00Z"),
				payment("traveler-1", PaymentMethod.CARD, PaymentStatus.REFUNDED,
						"capture-card-2", "2026-01-02T10:00:00Z"),
				payment("traveler-1", PaymentMethod.PAYPAL, PaymentStatus.CREATED,
						null, "2026-01-03T10:00:00Z"),
				payment("traveler-2", PaymentMethod.PAYPAL, PaymentStatus.SUCCEEDED,
						"other-user-capture", "2026-01-04T10:00:00Z")));

		var stats = paymentRepository.findCapturedMethodStats("traveler-1");

		assertThat(stats).containsExactly(new travel_plan.payment.dto.response.PaymentMethodStat(
				PaymentMethod.CARD, 2, Instant.parse("2026-01-02T10:00:00Z")));
	}

	private static Payment payment(String travelerId, PaymentMethod method, PaymentStatus status,
			String captureId, String completedAt) {
		Payment payment = Payment.create(UUID.randomUUID(), UUID.randomUUID(), travelerId,
				PaymentProvider.PAYPAL, method, BigDecimal.TEN, "USD");
		payment.setStatus(status);
		payment.setProviderCaptureId(captureId);
		payment.setCompletedAt(Instant.parse(completedAt));
		return payment;
	}

}
