
package travel_plan.api_gateway.security;

import java.nio.charset.StandardCharsets;

import javax.crypto.SecretKey;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

@Service
public class jwtUtil {

    private final SecretKey signingKey;

    public jwtUtil(@Value("${jwt.secret}") String secretKey) {
        byte[] bytes = secretKey.getBytes(StandardCharsets.UTF_8);

        if (bytes.length < 32) {
            throw new IllegalStateException(
                "jwt.secret must be at least 32 bytes"
            );
        }

        this.signingKey = Keys.hmacShaKeyFor(bytes);
    }

    public Claims parseClaims(String token) {
        return Jwts.parser()
                .verifyWith(signingKey)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }
}
