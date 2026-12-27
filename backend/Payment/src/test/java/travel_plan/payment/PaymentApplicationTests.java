package travel_plan.payment;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import travel_plan.payment.model.PaymentGateway;
import travel_plan.payment.model.enums.PaymentEnvironment;
import travel_plan.payment.model.enums.PaymentProvider;
import travel_plan.payment.repository.PaymentGatewayRepository;

@SpringBootTest
class PaymentApplicationTests {

	@Autowired
	private PaymentGatewayRepository repository;

	@BeforeEach
	void clearGateways() {
		repository.deleteAll();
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

}
