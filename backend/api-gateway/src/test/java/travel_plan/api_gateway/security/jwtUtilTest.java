package travel_plan.api_gateway.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import javax.crypto.SecretKey;

import org.junit.jupiter.api.Test;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;

class jwtUtilTest {

	private static final String SECRET = Base64.getEncoder()
			.encodeToString("unit-test-secret-key-unit-test-32".getBytes(StandardCharsets.UTF_8));

	@Test
	void parsesSignedJwtClaims() {
		jwtUtil util = new jwtUtil(SECRET);
		SecretKey key = Keys.hmacShaKeyFor(Decoders.BASE64.decode(SECRET));

		String token = Jwts.builder()
				.setSubject("user-123")
				.claim("role", "ADMIN")
				.signWith(key)
				.compact();

		Claims claims = util.parseClaims(token);

		assertEquals("user-123", claims.getSubject());
		assertEquals("ADMIN", claims.get("role"));
	}

	@Test
	void rejectsInvalidJwt() {
		jwtUtil util = new jwtUtil(SECRET);

		assertThrows(Exception.class, () -> util.parseClaims("not-a-jwt"));
	}
}
