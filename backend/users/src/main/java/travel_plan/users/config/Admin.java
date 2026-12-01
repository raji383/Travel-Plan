
package travel_plan.users.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;

import travel_plan.users.model.Role;
import travel_plan.users.model.User;
import travel_plan.users.repository.UserRepository;

@Configuration
public class Admin {

    @Bean
    CommandLineRunner seedDefaultAdmin(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            @Value("${app.admin.email:}") String adminEmail,
            @Value("${app.admin.password:}") String adminPassword) {

        return args -> {
            boolean emailMissing = adminEmail == null || adminEmail.isBlank();
            boolean passwordMissing = adminPassword == null || adminPassword.isBlank();

            if (emailMissing && passwordMissing) {
                return;
            }

            if (emailMissing || passwordMissing) {
                throw new IllegalStateException(
                        "Both ADMIN_EMAIL and ADMIN_PASSWORD must be configured.");
            }

            if (adminPassword.length() < 12) {
                throw new IllegalStateException(
                        "ADMIN_PASSWORD must contain at least 12 characters.");
            }

            String normalizedEmail = adminEmail.trim().toLowerCase();

            if (userRepository.existsByEmail(normalizedEmail)) {
                return;
            }

            User admin = new User();
            admin.setFirstName("Admin");
            admin.setLastName("User");
            admin.setEmail(normalizedEmail);
            admin.setPassword(passwordEncoder.encode(adminPassword));
            admin.setRole(Role.ADMIN);

            userRepository.save(admin);
        };
    }
}
