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
    void recognizesProtectedAdministrationPaths() {
        assertTrue(policy.isProtectedAdministrationPath("/api/users"));
        assertTrue(policy.isProtectedAdministrationPath("/api/users/123"));
        assertTrue(policy.isProtectedAdministrationPath("/api/users/123/roles"));
        assertTrue(policy.isProtectedAdministrationPath("/api/payment-gateway"));
        assertTrue(policy.isProtectedAdministrationPath("/api/payment-gateway/123"));
        assertTrue(policy.isProtectedAdministrationPath("/api/payment-gateway/123/unknown"));
        assertTrue(policy.isProtectedAdministrationPath("/api/payments"));
        assertTrue(policy.isProtectedAdministrationPath("/api/payments/123"));
        assertTrue(policy.isProtectedAdministrationPath("/api/subscriptions/me"));
        assertTrue(policy.isProtectedAdministrationPath("/api/travels"));
        assertTrue(policy.isProtectedAdministrationPath("/api/travels/123"));
        assertTrue(policy.isProtectedAdministrationPath("/api/feedback"));
        assertTrue(policy.isProtectedAdministrationPath("/api/feedback/admin"));
        assertTrue(policy.isProtectedAdministrationPath("/api/feedback/manager"));
        assertTrue(policy.isProtectedAdministrationPath("/api/managers/123/stats"));
        assertTrue(policy.isProtectedAdministrationPath("/api/traveler/role-request"));
        assertTrue(policy.isProtectedAdministrationPath("/api/recommendations"));
        assertTrue(policy.isProtectedAdministrationPath("/api/recommendations/history"));
        assertTrue(policy.isProtectedAdministrationPath("/api/reports"));
        assertTrue(policy.isProtectedAdministrationPath("/api/reports/my"));
        assertTrue(policy.isProtectedAdministrationPath("/api/reports/123/status"));
        assertFalse(policy.isProtectedAdministrationPath("/api/users-extra"));
        assertFalse(policy.isProtectedAdministrationPath("/api/payment-gateway-extra"));
        assertFalse(policy.isProtectedAdministrationPath("/api/payments-extra"));
        assertFalse(policy.isProtectedAdministrationPath("/api/subscriptions-extra"));
        assertFalse(policy.isProtectedAdministrationPath("/api/travels-extra"));
        assertFalse(policy.isProtectedAdministrationPath("/api/traveler/role-request-extra"));
        assertFalse(policy.isProtectedAdministrationPath("/api/recommendations-extra"));
        assertFalse(policy.isProtectedAdministrationPath("/api/reports-extra"));
        assertFalse(policy.isProtectedAdministrationPath("/api/trips"));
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
    void mapsPublicManagerPageEndpointsForDedicatedPrivilege() {
        assertEquals(Optional.of(Privilege.MANAGER_PUBLIC_PAGE_READ),
                policy.requiredPrivilege(HttpMethod.GET, "/api/users/123/public-profile"));
        assertEquals(Optional.of(Privilege.MANAGER_PUBLIC_PAGE_READ),
                policy.requiredPrivilege(HttpMethod.GET, "/api/managers/123/stats"));
        assertEquals(Optional.of(Privilege.MANAGER_PUBLIC_PAGE_READ),
                policy.requiredPrivilege(HttpMethod.GET, "/api/feedback/managers/123/ratings"));
        assertEquals(Optional.empty(),
                policy.requiredPrivilege(HttpMethod.GET, "/internal/travels/managers/123/travel-ids"));
    }

    @Test
    void mapsPaymentGatewayCollectionReadAndCreatePrivileges() {
        assertEquals(
                Optional.of(Privilege.PAYMENT_GATEWAY_READ),
                policy.requiredPrivilege(HttpMethod.GET, "/api/payment-gateway"));
        assertEquals(
                Optional.of(Privilege.PAYMENT_GATEWAY_CREATE),
                policy.requiredPrivilege(HttpMethod.POST, "/api/payment-gateway"));
        assertEquals(
                Optional.empty(),
                policy.requiredPrivilege(HttpMethod.PUT, "/api/payment-gateway"));
        assertEquals(
                Optional.empty(),
                policy.requiredPrivilege(HttpMethod.DELETE, "/api/payment-gateway"));
    }

    @Test
    void mapsPaymentGatewayResourcePrivileges() {
        assertEquals(
                Optional.of(Privilege.PAYMENT_GATEWAY_READ),
                policy.requiredPrivilege(HttpMethod.GET, "/api/payment-gateway/123"));
        assertEquals(
                Optional.empty(),
                policy.requiredPrivilege(HttpMethod.POST, "/api/payment-gateway/123"));
        assertEquals(
                Optional.of(Privilege.PAYMENT_GATEWAY_UPDATE),
                policy.requiredPrivilege(HttpMethod.PUT, "/api/payment-gateway/123"));
        assertEquals(
                Optional.of(Privilege.PAYMENT_GATEWAY_DELETE),
                policy.requiredPrivilege(HttpMethod.DELETE, "/api/payment-gateway/123"));
    }

    @Test
    void mapsPaymentOperationsToTravelerPaymentPrivileges() {
        assertEquals(
                Optional.of(Privilege.PAYMENT_READ),
                policy.requiredPrivilege(HttpMethod.GET, "/api/payments"));
        assertEquals(
                Optional.of(Privilege.PAYMENT_CREATE),
                policy.requiredPrivilege(HttpMethod.POST, "/api/payments"));
        assertEquals(
                Optional.of(Privilege.PAYMENT_READ),
                policy.requiredPrivilege(HttpMethod.GET, "/api/payments/123"));
        assertEquals(
                Optional.of(Privilege.PAYMENT_READ),
                policy.requiredPrivilege(HttpMethod.GET, "/api/payments/me/stats"));
        assertEquals(
                Optional.of(Privilege.PAYMENT_CREATE),
                policy.requiredPrivilege(HttpMethod.POST, "/api/payments/123/confirm"));
        assertEquals(
                Optional.empty(),
                policy.requiredPrivilege(HttpMethod.DELETE, "/api/payments/123"));
    }

    @Test
    void mapsSubscriptionOperationsToTravelerAndManagerPrivileges() {
        assertEquals(
                Optional.of(Privilege.SUBSCRIPTION_READ),
                policy.requiredPrivilege(HttpMethod.GET, "/api/subscriptions/me"));
        assertEquals(
                Optional.of(Privilege.SUBSCRIPTION_READ),
                policy.requiredPrivilege(HttpMethod.GET, "/api/subscriptions/me/stats"));
        assertEquals(
                Optional.of(Privilege.SUBSCRIPTION_READ),
                policy.requiredPrivilege(HttpMethod.GET, "/api/subscriptions/sub-123"));
        assertEquals(
                Optional.of(Privilege.SUBSCRIPTION_DELETE),
                policy.requiredPrivilege(HttpMethod.POST, "/api/subscriptions/sub-123/cancel"));
        assertEquals(
                Optional.of(Privilege.SUBSCRIPTION_CREATE),
                policy.requiredPrivilege(HttpMethod.POST, "/api/travels/travel-123/subscriptions"));
        assertEquals(
                Optional.of(Privilege.MANAGER_TRAVELERS_READ),
                policy.requiredPrivilege(HttpMethod.GET, "/api/travels/travel-123/subscriptions"));
        assertEquals(
                Optional.of(Privilege.MANAGER_TRAVELERS_READ),
                policy.requiredPrivilege(HttpMethod.GET, "/api/travels/travel-123/subscribers/traveler-9/profile"));
        assertEquals(
                Optional.empty(),
                policy.requiredPrivilege(HttpMethod.DELETE, "/api/subscriptions/sub-123"));
    }

    @Test
    void mapsTravelCollectionAndResourcePrivileges() {
        assertEquals(
                Optional.of(Privilege.TRAVEL_READ),
                policy.requiredPrivilege(HttpMethod.GET, "/api/travels"));
        assertEquals(
                Optional.of(Privilege.TRAVEL_CREATE),
                policy.requiredPrivilege(HttpMethod.POST, "/api/travels"));
        assertEquals(
                Optional.of(Privilege.TRAVEL_READ),
                policy.requiredPrivilege(HttpMethod.GET, "/api/travels/123"));
        assertEquals(
                Optional.of(Privilege.TRAVEL_UPDATE),
                policy.requiredPrivilege(HttpMethod.PUT, "/api/travels/123"));
        assertEquals(
                Optional.of(Privilege.TRAVEL_UPDATE),
                policy.requiredPrivilege(HttpMethod.PATCH, "/api/travels/123/status"));
        assertEquals(
                Optional.of(Privilege.TRAVEL_DELETE),
                policy.requiredPrivilege(HttpMethod.DELETE, "/api/travels/123"));
    }

    @Test
    void mapsNestedTravelEndpointsAndCancellation() {
        assertEquals(
                Optional.of(Privilege.TRAVEL_READ),
                policy.requiredPrivilege(HttpMethod.GET, "/api/travels/destinations/popular"));
        assertEquals(
                Optional.of(Privilege.TRAVEL_CREATE),
                policy.requiredPrivilege(HttpMethod.POST, "/api/travels/123/destinations"));
        assertEquals(
                Optional.of(Privilege.TRAVEL_UPDATE),
                policy.requiredPrivilege(HttpMethod.POST, "/api/travels/123/cancel"));
    }

    @Test
    void mapsRoleChangeRequestOperationsToDedicatedPrivileges() {
        assertEquals(
                Optional.of(Privilege.ROLE_CHANGE_REQUEST_READ_OWN),
                policy.requiredPrivilege(HttpMethod.GET, "/api/traveler/role-request"));
        assertEquals(
                Optional.of(Privilege.ROLE_CHANGE_REQUEST_CREATE),
                policy.requiredPrivilege(HttpMethod.POST, "/api/traveler/role-request"));
        assertEquals(
                Optional.of(Privilege.ROLE_CHANGE_REQUEST_READ),
                policy.requiredPrivilege(HttpMethod.GET, "/api/users/role-requests"));
        assertEquals(
                Optional.of(Privilege.ROLE_CHANGE_REQUEST_REVIEW),
                policy.requiredPrivilege(HttpMethod.POST, "/api/users/role-requests/123/approve"));
        assertEquals(
                Optional.of(Privilege.ROLE_CHANGE_REQUEST_REVIEW),
                policy.requiredPrivilege(HttpMethod.POST, "/api/users/role-requests/123/reject"));
        assertEquals(
                Optional.empty(),
                policy.requiredPrivilege(HttpMethod.DELETE, "/api/traveler/role-request"));
    }

    @Test
    void mapsFeedbackEndpointsToPrivileges() {
        assertEquals(
                Optional.of(Privilege.FEEDBACK_READ),
                policy.requiredPrivilege(HttpMethod.GET, "/api/feedback/me"));
        assertEquals(
                Optional.of(Privilege.FEEDBACK_READ),
                policy.requiredPrivilege(HttpMethod.GET, "/api/feedback/travels/123"));
        assertEquals(
                Optional.of(Privilege.FEEDBACK_READ),
                policy.requiredPrivilege(HttpMethod.GET, "/api/feedback/manager"));
        assertEquals(
                Optional.of(Privilege.MANAGER_TRAVELERS_READ),
                policy.requiredPrivilege(HttpMethod.GET, "/api/feedback/manager/travelers/traveler-9"));
        assertEquals(
                Optional.of(Privilege.FEEDBACK_READ),
                policy.requiredPrivilege(HttpMethod.GET, "/api/feedback/admin"));
        assertEquals(
                Optional.of(Privilege.FEEDBACK_CREATE),
                policy.requiredPrivilege(HttpMethod.POST, "/api/feedback/travels/123"));
        assertEquals(
                Optional.of(Privilege.FEEDBACK_DELETE),
                policy.requiredPrivilege(HttpMethod.DELETE, "/api/feedback/123"));
    }


    @Test
    void mapsReportEndpointsToPrivileges() {
        assertEquals(
                Optional.of(Privilege.REPORT_READ_OWN),
                policy.requiredPrivilege(HttpMethod.GET, "/api/reports/my"));
        assertEquals(
                Optional.of(Privilege.REPORT_READ),
                policy.requiredPrivilege(HttpMethod.GET, "/api/reports"));
        assertEquals(
                Optional.of(Privilege.REPORT_CREATE),
                policy.requiredPrivilege(HttpMethod.POST, "/api/reports"));
        assertEquals(
                Optional.of(Privilege.REPORT_UPDATE),
                policy.requiredPrivilege(HttpMethod.PATCH, "/api/reports/123/status"));
        assertEquals(
                Optional.empty(),
                policy.requiredPrivilege(HttpMethod.DELETE, "/api/reports/123"));
    }

    @Test
    void mapsRecommendationEndpointsToRecommendationReadPrivilege() {
        assertEquals(
                Optional.of(Privilege.RECOMMENDATION_READ),
                policy.requiredPrivilege(HttpMethod.GET, "/api/recommendations"));
        assertEquals(
                Optional.of(Privilege.RECOMMENDATION_READ),
                policy.requiredPrivilege(HttpMethod.GET, "/api/recommendations/history"));
        assertEquals(
                Optional.empty(),
                policy.requiredPrivilege(HttpMethod.POST, "/api/recommendations"));
        assertEquals(
                Optional.empty(),
                policy.requiredPrivilege(HttpMethod.DELETE, "/api/recommendations/history"));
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
        assertEquals(
                Optional.empty(),
                policy.requiredPrivilege(HttpMethod.PATCH, "/api/payment-gateway/123"));
        assertEquals(
                Optional.empty(),
                policy.requiredPrivilege(HttpMethod.GET, "/api/payment-gateway/123/unknown"));
    }
}
