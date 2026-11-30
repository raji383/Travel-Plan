package travel_plan.users.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.charset.StandardCharsets;

import javax.crypto.SecretKey;

import org.junit.jupiter.api.Test;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import travel_plan.users.model.User;

class JwtServiceTest {

    private static final String SECRET = "unit-test-secret-unit-test-secret-1234";

    private static SecretKey keyFor(String secret) {
        return Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }

    private static User user() {
        User user = new User();
        user.setId("42");
        user.setUsername("reda");
        user.setRole("ADMIN");
        return user;
    }

    @Test
    void generateToken_containsUserClaimsAndConfiguredLifetime() {
        JwtService service = new JwtService(SECRET, 5);

        String token = service.generateToken(user());

        Claims claims = Jwts.parser().verifyWith(keyFor(SECRET)).build()
                .parseSignedClaims(token).getPayload();
        assertThat(claims.getSubject()).isEqualTo("42");
        assertThat(claims.get("username", String.class)).isEqualTo("reda");
        assertThat(claims.get("role", String.class)).isEqualTo("ADMIN");
        assertThat(claims.getExpiration().getTime() - claims.getIssuedAt().getTime())
                .isEqualTo(5 * 60 * 1000L);
    }

    @Test
    void constructor_rejectsSecretShorterThan32Bytes() {
        assertThatThrownBy(() -> new JwtService("too-short", 60))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("32");
    }

    @Test
    void token_isRejectedWhenVerifiedWithAnotherKey() {
        String token = new JwtService(SECRET, 5).generateToken(user());
        SecretKey otherKey = keyFor("another-secret-another-secret-123456");

        assertThatThrownBy(() -> Jwts.parser().verifyWith(otherKey).build().parseSignedClaims(token))
                .isInstanceOf(JwtException.class);
    }

    @Test
    void token_isRejectedAfterItExpires() {
        String token = new JwtService(SECRET, -1).generateToken(user());
        SecretKey key = keyFor(SECRET);

        assertThatThrownBy(() -> Jwts.parser().verifyWith(key).build().parseSignedClaims(token))
                .isInstanceOf(ExpiredJwtException.class);
    }
}