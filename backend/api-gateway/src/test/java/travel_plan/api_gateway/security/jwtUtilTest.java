package travel_plan.api_gateway.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import javax.crypto.SecretKey;

import org.junit.jupiter.api.Test;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import io.jsonwebtoken.security.SignatureException;

class jwtUtilTest {

	private static final String SECRET = Base64.getEncoder()
			.encodeToString("unit-test-secret-key-unit-test-32".getBytes(StandardCharsets.UTF_8));

	@Test
	void parsesSignedJwtClaims() {
		jwtUtil util = new jwtUtil(SECRET);
		SecretKey key = Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8));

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

		assertThrows(JwtException.class, () -> util.parseClaims("not-a-jwt"));
	}

	@Test
	void rejectsSigningSecretsShorterThan32Bytes() {
		assertThrows(IllegalStateException.class, () -> new jwtUtil("short-secret"));
	}

	@Test
	void rejectsJwtSignedWithADifferentKey() {
		jwtUtil util = new jwtUtil(SECRET);
		SecretKey differentKey = Keys.hmacShaKeyFor(
				"another-unit-test-secret-key-32-bytes".getBytes(StandardCharsets.UTF_8));
		String token = Jwts.builder()
				.setSubject("user-123")
				.signWith(differentKey)
				.compact();

		assertThrows(SignatureException.class, () -> util.parseClaims(token));
	}
}
