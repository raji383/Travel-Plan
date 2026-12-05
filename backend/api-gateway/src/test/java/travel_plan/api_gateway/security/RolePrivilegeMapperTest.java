package travel_plan.api_gateway.security;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import travel_plan.api_gateway.model.Privilege;

class RolePrivilegeMapperTest {

    private final RolePrivilegeMapper mapper = new RolePrivilegeMapper();

    @Test
    void grantsConfiguredPrivilegesToAdmins() {
        for (Privilege privilege : Privilege.values()) {
            assertTrue(mapper.hasPrivilege("ADMIN", privilege));
        }
    }

    @Test
    void deniesPrivilegesToUsersAndUnknownRoles() {
        assertFalse(mapper.hasPrivilege("USER", Privilege.USER_READ_ALL));
        assertFalse(mapper.hasPrivilege("USER", Privilege.PAYMENT_GATEWAY_READ));
        assertFalse(mapper.hasPrivilege("SUPPORT", Privilege.USER_READ_ALL));
    }

    @Test
    void matchesRoleNamesWithoutCaseSensitivity() {
        assertTrue(mapper.hasPrivilege("admin", Privilege.USER_CREATE));
    }

    @Test
    void rejectsNullRolesAndPrivileges() {
        assertFalse(mapper.hasPrivilege(null, Privilege.USER_READ_ALL));
        assertFalse(mapper.hasPrivilege("ADMIN", null));
    }
}
