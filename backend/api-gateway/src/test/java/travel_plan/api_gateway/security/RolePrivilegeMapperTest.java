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
    void allTravelerRolesCanReadTheirOwnTravelAndPaymentStats() {
        for (String role : new String[] { "TRAVELER", "TRAVEL_MANAGER", "ADMIN" }) {
            assertTrue(mapper.hasPrivilege(role, Privilege.SUBSCRIPTION_READ));
            assertTrue(mapper.hasPrivilege(role, Privilege.PAYMENT_READ));
        }
    }

    @Test
    void allThreeRolesCanReadPublicManagerPages() {
        for (String role : new String[] { "TRAVELER", "TRAVEL_MANAGER", "ADMIN" }) {
            assertTrue(mapper.hasPrivilege(role, Privilege.MANAGER_PUBLIC_PAGE_READ));
        }
    }

    @Test
    void deniesPrivilegesToUsersAndUnknownRoles() {
        assertFalse(mapper.hasPrivilege("USER", Privilege.USER_READ_ALL));
        assertFalse(mapper.hasPrivilege("TRAVELER", Privilege.USER_READ_ALL));
        assertTrue(mapper.hasPrivilege("TRAVELER", Privilege.SUBSCRIPTION_READ));
        assertTrue(mapper.hasPrivilege("TRAVELER", Privilege.SUBSCRIPTION_CREATE));
        assertFalse(mapper.hasPrivilege("TRAVELER", Privilege.MANAGER_TRAVELERS_READ));
        assertFalse(mapper.hasPrivilege("TRAVELER", Privilege.MANAGER_DASHBOARD_READ));
        assertTrue(mapper.hasPrivilege("TRAVELER", Privilege.PAYMENT_READ));
        assertFalse(mapper.hasPrivilege("TRAVELER", Privilege.PAYMENT_GATEWAY_READ));
        assertTrue(mapper.hasPrivilege("TRAVELER", Privilege.ROLE_CHANGE_REQUEST_CREATE));
        assertTrue(mapper.hasPrivilege("TRAVELER", Privilege.ROLE_CHANGE_REQUEST_READ_OWN));
        assertFalse(mapper.hasPrivilege("TRAVELER", Privilege.ROLE_CHANGE_REQUEST_READ));
        assertFalse(mapper.hasPrivilege("TRAVELER", Privilege.ROLE_CHANGE_REQUEST_REVIEW));
        assertTrue(mapper.hasPrivilege("TRAVELER", Privilege.RECOMMENDATION_READ));
        assertTrue(mapper.hasPrivilege("TRAVEL_MANAGER", Privilege.RECOMMENDATION_READ));
        assertTrue(mapper.hasPrivilege("ADMIN", Privilege.RECOMMENDATION_READ));
        assertFalse(mapper.hasPrivilege("SUPPORT", Privilege.RECOMMENDATION_READ));
        assertTrue(mapper.hasPrivilege("TRAVELER", Privilege.REPORT_CREATE));
        assertTrue(mapper.hasPrivilege("TRAVELER", Privilege.REPORT_READ_OWN));
        assertFalse(mapper.hasPrivilege("TRAVELER", Privilege.REPORT_READ));
        assertFalse(mapper.hasPrivilege("TRAVELER", Privilege.REPORT_UPDATE));
        assertTrue(mapper.hasPrivilege("TRAVEL_MANAGER", Privilege.REPORT_CREATE));
        assertTrue(mapper.hasPrivilege("TRAVEL_MANAGER", Privilege.REPORT_READ_OWN));
        assertFalse(mapper.hasPrivilege("TRAVEL_MANAGER", Privilege.REPORT_READ));
        assertFalse(mapper.hasPrivilege("TRAVEL_MANAGER", Privilege.REPORT_UPDATE));
        assertTrue(mapper.hasPrivilege("ADMIN", Privilege.REPORT_READ));
        assertTrue(mapper.hasPrivilege("ADMIN", Privilege.REPORT_UPDATE));
        assertTrue(mapper.hasPrivilege("TRAVELER", Privilege.FEEDBACK_READ));
        assertTrue(mapper.hasPrivilege("TRAVELER", Privilege.FEEDBACK_CREATE));
        assertFalse(mapper.hasPrivilege("TRAVELER", Privilege.FEEDBACK_DELETE));
        assertFalse(mapper.hasPrivilege("TRAVEL_MANAGER", Privilege.PAYMENT_GATEWAY_CREATE));
        assertTrue(mapper.hasPrivilege("TRAVEL_MANAGER", Privilege.SUBSCRIPTION_READ));
        assertTrue(mapper.hasPrivilege("TRAVEL_MANAGER", Privilege.SUBSCRIPTION_CREATE));
        assertTrue(mapper.hasPrivilege("TRAVEL_MANAGER", Privilege.TRAVEL_READ));
        assertTrue(mapper.hasPrivilege("TRAVEL_MANAGER", Privilege.PAYMENT_READ));
        assertTrue(mapper.hasPrivilege("TRAVEL_MANAGER", Privilege.MANAGER_TRAVELERS_READ));
        assertTrue(mapper.hasPrivilege("TRAVEL_MANAGER", Privilege.MANAGER_DASHBOARD_READ));
        assertTrue(mapper.hasPrivilege("TRAVEL_MANAGER", Privilege.FEEDBACK_READ));
        assertFalse(mapper.hasPrivilege("TRAVEL_MANAGER", Privilege.FEEDBACK_DELETE));
        assertTrue(mapper.hasPrivilege("ADMIN", Privilege.FEEDBACK_READ));
        assertTrue(mapper.hasPrivilege("ADMIN", Privilege.FEEDBACK_DELETE));
        assertFalse(mapper.hasPrivilege("TRAVEL_MANAGER", Privilege.ROLE_CHANGE_REQUEST_CREATE));
        assertFalse(mapper.hasPrivilege("TRAVEL_MANAGER", Privilege.ROLE_CHANGE_REQUEST_READ_OWN));
        assertFalse(mapper.hasPrivilege("TRAVEL_MANAGER", Privilege.ROLE_CHANGE_REQUEST_REVIEW));
        assertFalse(mapper.hasPrivilege("SUPPORT", Privilege.USER_READ_ALL));
    }

    @Test
    void matchesRoleNamesWithoutCaseSensitivity() {
        assertTrue(mapper.hasPrivilege("admin", Privilege.USER_CREATE));
        assertTrue(mapper.hasPrivilege("travel_manager", Privilege.TRAVEL_CREATE));
        assertTrue(mapper.hasPrivilege("traveler", Privilege.TRAVEL_READ));
        assertFalse(mapper.hasPrivilege("TRAVELER", Privilege.TRAVEL_CREATE));
    }

    @Test
    void rejectsNullRolesAndPrivileges() {
        assertFalse(mapper.hasPrivilege(null, Privilege.USER_READ_ALL));
        assertFalse(mapper.hasPrivilege("ADMIN", null));
    }
}
