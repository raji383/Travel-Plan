package travel_plan.api_gateway.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;

import travel_plan.api_gateway.model.Privilege;

class AuthorizationPolicyTest {

    private final AuthorizationPolicy policy = new AuthorizationPolicy();

    @Test
    void recognizesTheUsersAdministrationPath() {
        assertTrue(policy.isUsersAdminPath("/api/users"));
        assertTrue(policy.isUsersAdminPath("/api/users/123"));
        assertTrue(policy.isUsersAdminPath("/api/users/123/roles"));
        assertFalse(policy.isUsersAdminPath("/api/users-extra"));
        assertFalse(policy.isUsersAdminPath("/api/trips"));
    }

    @Test
    void mapsCollectionReadAndCreatePrivileges() {
        assertEquals(
                Optional.of(Privilege.USER_READ_ALL),
                policy.requiredPrivilege(HttpMethod.GET, "/api/users"));
        assertEquals(
                Optional.of(Privilege.USER_CREATE),
                policy.requiredPrivilege(HttpMethod.POST, "/api/users"));
        assertEquals(
                Optional.empty(),
                policy.requiredPrivilege(HttpMethod.PUT, "/api/users"));
        assertEquals(
                Optional.empty(),
                policy.requiredPrivilege(HttpMethod.DELETE, "/api/users"));
    }

    @Test
    void mapsResourceReadUpdateAndDeletePrivileges() {
        assertEquals(
                Optional.of(Privilege.USER_READ_ALL),
                policy.requiredPrivilege(HttpMethod.GET, "/api/users/123"));
        assertEquals(
                Optional.empty(),
                policy.requiredPrivilege(HttpMethod.POST, "/api/users/123"));
        assertEquals(
                Optional.of(Privilege.USER_UPDATE),
                policy.requiredPrivilege(HttpMethod.PUT, "/api/users/123"));
        assertEquals(
                Optional.of(Privilege.USER_DELETE),
                policy.requiredPrivilege(HttpMethod.DELETE, "/api/users/123"));
    }

    @Test
    void deniesUnmappedMethodsAndPaths() {
        assertEquals(
                Optional.empty(),
                policy.requiredPrivilege(HttpMethod.PATCH, "/api/users/123"));
        assertEquals(
                Optional.empty(),
                policy.requiredPrivilege(HttpMethod.GET, "/api/users/123/roles"));
        assertEquals(
                Optional.empty(),
                policy.requiredPrivilege(HttpMethod.GET, "/api/users-extra"));
    }
}
