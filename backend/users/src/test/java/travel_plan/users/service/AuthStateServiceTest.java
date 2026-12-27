package travel_plan.users.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.startsWith;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.HashOperations;
import org.springframework.data.redis.core.SetOperations;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import travel_plan.users.exception.ApiException;

@ExtendWith(MockitoExtension.class)
class AuthStateServiceTest {

    @Mock
    private StringRedisTemplate redis;

    @Mock
    private HashOperations<String, Object, Object> hashes;

    @Mock
    private SetOperations<String, String> sets;

    private AuthStateService service;

    @BeforeEach
    void setUp() {
        service = new AuthStateService(redis, Duration.ofDays(14));
        lenient().when(redis.opsForHash()).thenReturn(hashes);
        lenient().when(redis.opsForSet()).thenReturn(sets);
    }

    @AfterEach
    void clearTransactionSynchronization() {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @Test
    void syncActiveUserWritesStateAndExpiry() {
        UUID userId = UUID.randomUUID();

        service.syncActiveUser(userId, "TRAVELER", 3);

        verify(hashes).putAll("auth:user:" + userId,
                java.util.Map.of("ver", "3", "role", "TRAVELER", "status", "ACTIVE"));
        verify(redis).expire("auth:user:" + userId, Duration.ofMinutes(15));
    }

    @Test
    void afterCommitRunsImmediatelyOutsideTransaction() {
        AtomicBoolean ran = new AtomicBoolean();

        service.afterCommit(() -> ran.set(true));

        assertThat(ran).isTrue();
    }

    @Test
    void afterCommitDefersWorkUntilTransactionCommits() {
        AtomicBoolean ran = new AtomicBoolean();
        TransactionSynchronizationManager.initSynchronization();

        service.afterCommit(() -> ran.set(true));
        assertThat(ran).isFalse();
        TransactionSynchronizationManager.getSynchronizations()
                .forEach(synchronization -> synchronization.afterCommit());

        assertThat(ran).isTrue();
    }

    @Test
    void createSessionStoresRefreshTokenAndReturnsRawToken() {
        UUID userId = UUID.randomUUID();

        String rawToken = service.createSession(userId, "TRAVELER", 0);

        assertThat(rawToken).isNotBlank();
        verify(hashes).putAll(eq("auth:user:" + userId), any());
        verify(hashes).putAll(startsWith("auth:rt:"), any());
        verify(sets).add(startsWith("auth:family:"), any(String.class));
        verify(sets).add(eq("auth:families:" + userId), any(String.class));
    }

    @Test
    void rotateCreatesNextRefreshTokenOnSuccessfulConsumption() {
        UUID userId = UUID.randomUUID();
        String familyId = UUID.randomUUID().toString();
        when(redis.execute(any(), anyList(), any(), any()))
                .thenReturn("OK:" + userId + ":" + familyId);

        AuthStateService.RotatedToken rotated = service.rotate("old-refresh-token");

        assertThat(rotated.userId()).isEqualTo(userId);
        assertThat(rotated.familyId()).isEqualTo(familyId);
        assertThat(rotated.rawRefreshToken()).isNotBlank().isNotEqualTo("old-refresh-token");
    }

    @Test
    void rotateRejectsMissingTokenAndMissingRedisEntry() {
        assertApiError(() -> service.rotate(" "), HttpStatus.UNAUTHORIZED);
        when(redis.execute(any(), anyList(), any(), any())).thenReturn("MISSING");

        assertApiError(() -> service.rotate("refresh-token"), HttpStatus.UNAUTHORIZED);
    }

    @Test
    void rotateRejectsConcurrentGraceWindowUse() {
        when(redis.execute(any(), anyList(), any(), any())).thenReturn("GRACE");

        assertApiError(() -> service.rotate("refresh-token"), HttpStatus.CONFLICT);
    }

    @Test
    void rotateRevokesFamilyWhenRefreshTokenWasReused() {
        UUID userId = UUID.randomUUID();
        String familyId = UUID.randomUUID().toString();
        when(redis.execute(any(), anyList(), any(), any()))
                .thenReturn("REUSED:" + userId + ":" + familyId);
        when(sets.members("auth:family:" + familyId)).thenReturn(Set.of());

        assertApiError(() -> service.rotate("reused-refresh-token"), HttpStatus.UNAUTHORIZED);

        verify(sets).remove("auth:families:" + userId, familyId);
        verify(redis).delete("auth:family:" + familyId);
    }

    @Test
    void revokeByRawTokenIgnoresBlankAndRevokesKnownFamily() {
        UUID userId = UUID.randomUUID();
        String familyId = UUID.randomUUID().toString();
        when(hashes.get(startsWith("auth:rt:"), eq("userId"))).thenReturn(userId.toString());
        when(hashes.get(startsWith("auth:rt:"), eq("familyId"))).thenReturn(familyId);
        when(sets.members("auth:family:" + familyId)).thenReturn(Set.of());

        service.revokeByRawToken(" ");
        verify(hashes, never()).get(anyString(), any());

        service.revokeByRawToken("refresh-token");

        verify(sets).remove("auth:families:" + userId, familyId);
    }

    @Test
    void revokeByRawTokenLeavesUnknownTokenAlone() {
        when(hashes.get(startsWith("auth:rt:"), eq("userId"))).thenReturn(null);

        service.revokeByRawToken("unknown-token");

        verify(sets, never()).remove(any(), any());
    }

    @Test
    void revokeAllSessionsDeletesEachFamilyAndFamilyIndex() {
        UUID userId = UUID.randomUUID();
        when(sets.members("auth:families:" + userId)).thenReturn(Set.of("family-a", "family-b"));
        when(sets.members("auth:family:family-a")).thenReturn(Set.of("hash-a"));
        when(sets.members("auth:family:family-b")).thenReturn(Set.of());

        service.revokeAllSessions(userId);

        verify(redis).delete(List.of("auth:rt:hash-a"));
        verify(redis).delete("auth:family:family-a");
        verify(redis).delete("auth:family:family-b");
        verify(redis).delete("auth:families:" + userId);
    }

    @Test
    void markUserDeletedWritesTombstoneAfterRevokingSessions() {
        UUID userId = UUID.randomUUID();
        when(sets.members("auth:families:" + userId)).thenReturn(null);

        service.markUserDeleted(userId);

        verify(redis).delete("auth:user:" + userId);
        verify(hashes).put("auth:user:" + userId, "status", "DELETED");
        verify(redis).expire("auth:user:" + userId, Duration.ofHours(2));
    }

    private static void assertApiError(ThrowingCallable action, HttpStatus expectedStatus) {
        assertThatThrownBy(action)
                .isInstanceOfSatisfying(ApiException.class,
                        exception -> assertThat(exception.getStatus()).isEqualTo(expectedStatus));
    }
}