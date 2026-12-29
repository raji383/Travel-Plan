package travel_plan.reports;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mockStatic;

import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.springframework.boot.SpringApplication;

class ReportsApplicationMainTest {

    @Test
    void mainDelegatesToSpringApplication() {
        try (MockedStatic<SpringApplication> springApplication = mockStatic(SpringApplication.class)) {
            ReportsApplication.main(new String[] { "--test" });

            springApplication.verify(() ->
                    SpringApplication.run(eq(ReportsApplication.class), any(String[].class)));
        }
    }
}
