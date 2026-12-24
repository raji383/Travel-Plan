package travel_plan.payment.config;

import javax.sql.DataSource;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.stereotype.Component;

/** Applies database constraints that cannot be represented by portable JPA annotations. */
@Component
public class PaymentSchemaInitializer implements ApplicationRunner {

    private final DataSource dataSource;

    public PaymentSchemaInitializer(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @Override
    public void run(ApplicationArguments args) throws Exception {
        // The migration uses PostgreSQL partial-index syntax. H2 is used by the
        // unit and application-context tests and does not support that syntax.
        try (var connection = dataSource.getConnection()) {
            if (!connection.getMetaData().getDatabaseProductName().equalsIgnoreCase("PostgreSQL")) {
                return;
            }
        }
        new ResourceDatabasePopulator(new ClassPathResource(
                "db/migration/V1__payment_active_subscription_unique_index.sql"))
                .execute(dataSource);
    }
}
