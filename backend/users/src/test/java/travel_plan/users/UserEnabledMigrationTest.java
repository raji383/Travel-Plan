package travel_plan.users;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;

class UserEnabledMigrationTest {

    @Test
    void migrationEnablesExistingUsersAndDefaultsNewUsersToEnabled() {
        DriverManagerDataSource dataSource = new DriverManagerDataSource();
        dataSource.setDriverClassName("org.h2.Driver");
        dataSource.setUrl("jdbc:h2:mem:user_enabled_migration;MODE=PostgreSQL;DB_CLOSE_DELAY=-1");
        dataSource.setUsername("sa");
        dataSource.setPassword("");

        JdbcTemplate jdbc = new JdbcTemplate(dataSource);
        jdbc.execute("CREATE TABLE users (id INTEGER PRIMARY KEY)");
        jdbc.update("INSERT INTO users (id) VALUES (1)");

        new ResourceDatabasePopulator(
                new ClassPathResource("db/manual/001_add_enabled_to_users.sql"))
                .execute(dataSource);

        assertThat(jdbc.queryForObject(
                "SELECT enabled FROM users WHERE id = 1", Boolean.class)).isTrue();

        jdbc.update("INSERT INTO users (id) VALUES (2)");
        assertThat(jdbc.queryForObject(
                "SELECT enabled FROM users WHERE id = 2", Boolean.class)).isTrue();
    }
}
