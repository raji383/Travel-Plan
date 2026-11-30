package travel_plan.api_gateway;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mockStatic;

import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.springframework.boot.SpringApplication;

class ApiGatewayApplicationMainTest {

	@Test
	void mainDelegatesToSpringApplication() {
		try (MockedStatic<SpringApplication> springApplication = mockStatic(SpringApplication.class)) {
			ApiGatewayApplication.main(new String[] { "--test" });

			springApplication.verify(
					() -> SpringApplication.run(eq(ApiGatewayApplication.class), any(String[].class)));
		}
	}

}
