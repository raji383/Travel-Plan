
package travel_plan.users.config;

import java.nio.charset.StandardCharsets;
import java.util.Locale;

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

            int passwordByteLength = adminPassword.getBytes(StandardCharsets.UTF_8).length;
            if (adminPassword.codePointCount(0, adminPassword.length()) < 12 || passwordByteLength > 72) {
                throw new IllegalStateException(
                        "ADMIN_PASSWORD must be at least 12 characters and at most 72 UTF-8 bytes.");
            }

            String normalizedEmail = adminEmail.trim().toLowerCase(Locale.ROOT);

            if (userRepository.existsByEmail(normalizedEmail)) {
                return;
            }

            User admin = new User();
            admin.setFirstName("Admin");
            admin.setLastName("User");
            admin.setEmail(normalizedEmail);
            admin.setPassword(passwordEncoder.encode(adminPassword));
            admin.setRole(Role.ADMIN);
            admin.setEnabled(true);

            userRepository.save(admin);
        };
    }
}
