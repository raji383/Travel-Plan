package travel_plan.eureka;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mockStatic;

import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.springframework.boot.SpringApplication;

class EurekaApplicationMainTest {

	@Test
	void mainDelegatesToSpringApplication() {
		try (MockedStatic<SpringApplication> springApplication = mockStatic(SpringApplication.class)) {
			EurekaApplication.main(new String[] { "--test" });

			springApplication.verify(() -> SpringApplication.run(eq(EurekaApplication.class), any(String[].class)));
		}
	}

}
