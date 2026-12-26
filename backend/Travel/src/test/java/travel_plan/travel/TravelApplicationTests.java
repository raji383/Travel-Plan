package travel_plan.travel;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(properties = { "INTERNAL_TOKEN=test-internal-token", "travel.payment-release-outbox.enabled=false" })
class TravelApplicationTests {

	@Test
	void contextLoads() {
	}

}
