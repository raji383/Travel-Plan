package travel_plan.users.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.server.ResponseStatusException;

import travel_plan.users.exception.ApiException;


@Service
public class AuthStateService {
    private static final long GRACE_WINDOW_MS = 15_000L;
    private static final Duration DELETED_TOMBSTONE_TTL = Duration.ofHours(2);
    private static final Duration ACTIVE_STATE_TTL = Duration.ofMinutes(15);

    private static final DefaultRedisScript<String> CONSUME_RT_SCRIPT = new DefaultRedisScript<>("""
        local key = KEYS[1]
        local now = tonumber(ARGV[1])
        local graceMs = tonumber(ARGV[2])
        if redis.call('EXISTS', key) == 0 then
            return 'MISSING'
        end
        if redis.call('HGET', key, 'used') == '1' then
            local usedAt = tonumber(redis.call('HGET', key, 'usedAt') or '0')
            if (now - usedAt) <= graceMs then
                return 'GRACE'
            end
            return 'REUSED:' .. (redis.call('HGET', key, 'userId') or '')
                .. ':' .. (redis.call('HGET', key, 'familyId') or '')
        end
        local userId = redis.call('HGET', key, 'userId')
        local familyId = redis.call('HGET', key, 'familyId')
        redis.call('HSET', key, 'used', '1', 'usedAt', tostring(now))
        return 'OK:' .. userId .. ':' .. familyId
        """, String.class);

    private final StringRedisTemplate redis;
    private final Duration refreshTtl;
    private final SecureRandom random = new SecureRandom();

    public AuthStateService(
            StringRedisTemplate redis,
            @Value("${app.jwt.refresh-ttl:14d}") Duration refreshTtl) {
        this.redis = redis;
        this.refreshTtl = refreshTtl;
    }

    // --- User state sync (live Gateway check) ---

    public void syncActiveUser(UUID userId, String role, int tokenVersion) {
        String key = userKey(userId);
        redis.opsForHash().putAll(key, Map.of(
                "ver", String.valueOf(tokenVersion),
                "role", role,
                "status", "ACTIVE"
        ));
        redis.expire(key, ACTIVE_STATE_TTL);
    }

    public void markUserDeleted(UUID userId) {
        revokeAllSessions(userId);
        String key = userKey(userId);
        redis.delete(key);
        redis.opsForHash().put(key, "status", "DELETED");
        redis.expire(key, DELETED_TOMBSTONE_TTL);
    }

    /** Run Redis mutations only after Postgres commits so rollbacks never corrupt auth state. */
    public void afterCommit(Runnable action) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    action.run();
                }
            });
        } else {
            action.run();
        }
    }

    // --- Refresh token lifecycle ---

    public String createSession(UUID userId, String role, int tokenVersion) {
        syncActiveUser(userId, role, tokenVersion);
        String familyId = UUID.randomUUID().toString();
        return issueRefreshToken(userId, familyId);
    }

    public RotatedToken rotate(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) {
            throw  ApiException.unauthorized("Missing refresh token");
        }
        String hash = sha256Hex(rawToken);
        String result = redis.execute(
                CONSUME_RT_SCRIPT,
                List.of(rtKey(hash)),
                String.valueOf(Instant.now().toEpochMilli()),
                String.valueOf(GRACE_WINDOW_MS)
        );
        if (result == null || result.equals("MISSING")) {
            throw  ApiException.unauthorized("Invalid refresh token");
        }
        if (result.equals("GRACE")) {
            // Concurrent tab already rotated this token and received the new cookie
            throw  ApiException.conflict("Refresh already in progress");
        }
        if (result.startsWith("REUSED:")) {
            String[] parts = result.split(":");
            revokeFamily(UUID.fromString(parts[1]), parts[2]); // probable token theft
            throw  ApiException.unauthorized("Refresh token reused");
        }

        String[] parts = result.split(":");
        UUID userId = UUID.fromString(parts[1]);
        String familyId = parts[2];
        String nextRaw = issueRefreshToken(userId, familyId);
        return new RotatedToken(userId, familyId, nextRaw);
    }

    public void revokeByRawToken(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) return;
        String key = rtKey(sha256Hex(rawToken));
        String userId = (String) redis.opsForHash().get(key, "userId");
        String familyId = (String) redis.opsForHash().get(key, "familyId");
        if (userId != null && familyId != null) {
            revokeFamily(UUID.fromString(userId), familyId);
        }
    }

    public void revokeAllSessions(UUID userId) {
        String familiesKey = familiesKey(userId);
        Set<String> families = redis.opsForSet().members(familiesKey);
        if (families != null) {
            for (String familyId : families) {
                deleteFamilyTokens(familyId);
            }
        }
        redis.delete(familiesKey);
    }

    private String issueRefreshToken(UUID userId, String familyId) {
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        String raw = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        String hash = sha256Hex(raw);

        String rtKey = rtKey(hash);
        redis.opsForHash().putAll(rtKey, Map.of(
                "userId", userId.toString(),
                "familyId", familyId,
                "used", "0"
        ));
        redis.expire(rtKey, refreshTtl);

        String famKey = familyKey(familyId);
        redis.opsForSet().add(famKey, hash);
        redis.expire(famKey, refreshTtl);

        redis.opsForSet().add(familiesKey(userId), familyId);
        return raw;
    }

    private void revokeFamily(UUID userId, String familyId) {
        deleteFamilyTokens(familyId);
        redis.opsForSet().remove(familiesKey(userId), familyId);
    }

    private void deleteFamilyTokens(String familyId) {
        String famKey = familyKey(familyId);
        Set<String> hashes = redis.opsForSet().members(famKey);
        if (hashes != null && !hashes.isEmpty()) {
            redis.delete(hashes.stream().map(this::rtKey).toList());
        }
        redis.delete(famKey);
    }

    private String userKey(UUID userId) { return "auth:user:" + userId; }
    private String rtKey(String hash) { return "auth:rt:" + hash; }
    private String familyKey(String familyId) { return "auth:family:" + familyId; }
    private String familiesKey(UUID userId) { return "auth:families:" + userId; }

    private static String sha256Hex(String value) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    public record RotatedToken(UUID userId, String familyId, String rawRefreshToken) {}
}