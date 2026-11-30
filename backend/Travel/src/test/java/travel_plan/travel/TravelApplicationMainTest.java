package travel_plan.travel;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mockStatic;

import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.springframework.boot.SpringApplication;

class TravelApplicationMainTest {

	@Test
	void mainDelegatesToSpringApplication() {
		try (MockedStatic<SpringApplication> springApplication = mockStatic(SpringApplication.class)) {
			TravelApplication.main(new String[] { "--test" });

			springApplication.verify(() -> SpringApplication.run(eq(TravelApplication.class), any(String[].class)));
		}
	}

}
