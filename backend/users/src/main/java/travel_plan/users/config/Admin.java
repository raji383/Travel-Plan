package travel_plan.users.config;


import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;

import travel_plan.users.model.Role;
import travel_plan.users.model.User;
import travel_plan.users.repository.UserRepository;

@Configuration
public class Admin {
    private static final String DEFAULT_ADMIN_EMAIL = "admin@blog.com";
    private static final String DEFAULT_ADMIN_PASSWORD = "admin123";

    @Bean
    CommandLineRunner seedDefaultAdmin(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        return args -> {
            if (userRepository.existsByEmail(DEFAULT_ADMIN_EMAIL)) {
                return;
            }

            User admin = new User();
            admin.setFirstName("Admin");
            admin.setLastName("User");
            admin.setEmail(DEFAULT_ADMIN_EMAIL);
            admin.setPassword(passwordEncoder.encode(DEFAULT_ADMIN_PASSWORD));
            admin.setRole(Role.ADMIN);
            admin.setEnabled(true);
            userRepository.save(admin);
        };
    }

}