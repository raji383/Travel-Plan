package travel_plan.users.security;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

class SecurityConfigTest {

    @Test
    void passwordEncoder_isBCryptAndNeverStoresPlainText() {
        PasswordEncoder encoder = new SecurityConfig().passwordEncoder();

        String hash = encoder.encode("Passw0rd!");

        assertThat(encoder).isInstanceOf(BCryptPasswordEncoder.class);
        assertThat(hash).isNotEqualTo("Passw0rd!");
        assertThat(encoder.matches("Passw0rd!", hash)).isTrue();
        assertThat(encoder.matches("wrong", hash)).isFalse();
    }
}