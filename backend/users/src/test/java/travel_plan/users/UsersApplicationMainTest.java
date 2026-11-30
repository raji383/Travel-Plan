package travel_plan.users;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mockStatic;

import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.springframework.boot.SpringApplication;

class UsersApplicationMainTest {

	@Test
	void mainDelegatesToSpringApplication() {
		try (MockedStatic<SpringApplication> springApplication = mockStatic(SpringApplication.class)) {
			UsersApplication.main(new String[] { "--test" });

			springApplication.verify(() -> SpringApplication.run(eq(UsersApplication.class), any(String[].class)));
		}
	}

}
