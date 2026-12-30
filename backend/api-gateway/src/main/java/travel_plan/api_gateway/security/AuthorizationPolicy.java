package travel_plan.api_gateway.security;

import java.util.Optional;

import org.springframework.http.HttpMethod;
import org.springframework.http.server.PathContainer;
import org.springframework.stereotype.Component;
import org.springframework.web.util.pattern.PathPattern;
import org.springframework.web.util.pattern.PathPatternParser;

import travel_plan.api_gateway.model.Privilege;

@Component
public class AuthorizationPolicy {

    private final PathPattern managerPaypalEmail = PathPatternParser.defaultInstance
            .parse("/api/users/me/paypal-email");
    private final PathPattern paymentsEarnings = PathPatternParser.defaultInstance
            .parse("/api/payments/earnings/{*segments}");
    private final PathPattern adminPaymentsOverview = PathPatternParser.defaultInstance
            .parse("/api/payments/admin/overview");
    private final PathPattern paymentsPayouts = PathPatternParser.defaultInstance
            .parse("/api/payments/payouts/{*segments}");
    private final PathPattern usersCollection = PathPatternParser.defaultInstance.parse("/api/users");

    private final PathPattern userResource = PathPatternParser.defaultInstance.parse("/api/users/{id}");
    private final PathPattern publicManagerProfile = PathPatternParser.defaultInstance
            .parse("/api/users/{id}/public-profile");
    private final PathPattern publicManagerStats = PathPatternParser.defaultInstance
            .parse("/api/managers/{id}/stats");
    private final PathPattern managerOwnTravels = PathPatternParser.defaultInstance
            .parse("/api/managers/me/travels");
    private final PathPattern publicManagerRatings = PathPatternParser.defaultInstance
            .parse("/api/feedback/managers/{id}/ratings");

    private final PathPattern roleChangeRequests = PathPatternParser.defaultInstance
            .parse("/api/users/role-requests");
    private final PathPattern roleChangeRequestApprove = PathPatternParser.defaultInstance
            .parse("/api/users/role-requests/{id}/approve");
    private final PathPattern roleChangeRequestReject = PathPatternParser.defaultInstance
            .parse("/api/users/role-requests/{id}/reject");
    private final PathPattern travelerRoleRequest = PathPatternParser.defaultInstance
            .parse("/api/traveler/role-request");

    private final PathPattern paymentGatewayCollection = PathPatternParser.defaultInstance
            .parse("/api/payment-gateway");

    private final PathPattern paymentGatewayResource = PathPatternParser.defaultInstance
            .parse("/api/payment-gateway/{id}");
    private final PathPattern paymentsCollection = PathPatternParser.defaultInstance.parse("/api/payments");
    private final PathPattern paymentsSubpath = PathPatternParser.defaultInstance.parse("/api/payments/{*segments}");
    private final PathPattern subscriptionsCollection = PathPatternParser.defaultInstance.parse("/api/subscriptions");
    private final PathPattern subscriptionMine = PathPatternParser.defaultInstance.parse("/api/subscriptions/me");
    private final PathPattern subscriptionMineStats = PathPatternParser.defaultInstance
            .parse("/api/subscriptions/me/stats");
    private final PathPattern subscriptionResource = PathPatternParser.defaultInstance.parse("/api/subscriptions/{id}");
    private final PathPattern subscriptionCancel = PathPatternParser.defaultInstance
            .parse("/api/subscriptions/{id}/cancel");
    private final PathPattern travelsCollection = PathPatternParser.defaultInstance.parse("/api/travels");
    private final PathPattern travelsSubpath = PathPatternParser.defaultInstance.parse("/api/travels/{*segments}");
    private final PathPattern adminTravelRankings = PathPatternParser.defaultInstance
            .parse("/api/travels/admin/rankings");
    private final PathPattern travelSubscriptions = PathPatternParser.defaultInstance
            .parse("/api/travels/{travelId}/subscriptions");
    private final PathPattern travelSubscriberProfile = PathPatternParser.defaultInstance
            .parse("/api/travels/{travelId}/subscribers/{travelerId}/profile");

    
    private final PathPattern reportsCollection = PathPatternParser.defaultInstance.parse("/api/reports");
    private final PathPattern reportsMine = PathPatternParser.defaultInstance.parse("/api/reports/my");
    private final PathPattern reportStatus = PathPatternParser.defaultInstance.parse("/api/reports/{id}/status");
    private final PathPattern reportsManagerCount = PathPatternParser.defaultInstance
            .parse("/api/reports/manager/count");
    private final PathPattern feedbackTravel =
            PathPatternParser.defaultInstance.parse("/api/feedback/travels/{travelId}");
    private final PathPattern feedbackMine =
            PathPatternParser.defaultInstance.parse("/api/feedback/me");
    private final PathPattern feedbackManager =
            PathPatternParser.defaultInstance.parse("/api/feedback/manager");
    private final PathPattern feedbackManagerTraveler =
            PathPatternParser.defaultInstance.parse("/api/feedback/manager/travelers/{travelerId}");
    private final PathPattern feedbackAdmin =
            PathPatternParser.defaultInstance.parse("/api/feedback/admin");
    private final PathPattern feedbackResource =
            PathPatternParser.defaultInstance.parse("/api/feedback/{id}");
    private final PathPattern recommendationsCollection =
            PathPatternParser.defaultInstance.parse("/api/recommendations");
    private final PathPattern recommendationsSubpath =
            PathPatternParser.defaultInstance.parse("/api/recommendations/{*segments}");

    public boolean isProtectedAdministrationPath(String path) {
        return path.equals("/api/users")
                || path.startsWith("/api/users/")
                || path.equals("/api/payment-gateway")
                || path.startsWith("/api/payment-gateway/")
                || path.equals("/api/payments")
                || path.startsWith("/api/payments/")
                || path.equals("/api/subscriptions")
                || path.startsWith("/api/subscriptions/")
                || path.equals("/api/travels")
                || path.startsWith("/api/travels/")
                || path.equals("/api/managers")
                || path.startsWith("/api/managers/")
                || path.equals("/api/feedback")
                || path.startsWith("/api/feedback/")
                || path.equals("/api/recommendations")
                || path.startsWith("/api/recommendations/")
                || path.equals("/api/reports")
                || path.startsWith("/api/reports/")
                || path.equals("/api/traveler/role-request");
    }

    public Optional<Privilege> requiredPrivilege(
            HttpMethod method,
            String path) {
        PathContainer pathContainer = PathContainer.parsePath(path);

        boolean feedbackTravelMatch = feedbackTravel.matches(pathContainer);
        boolean feedbackMineMatch = feedbackMine.matches(pathContainer);
        boolean feedbackManagerMatch = feedbackManager.matches(pathContainer);
        boolean feedbackManagerTravelerMatch = feedbackManagerTraveler.matches(pathContainer);
        boolean feedbackAdminMatch = feedbackAdmin.matches(pathContainer);
        boolean publicManagerRatingsMatch = publicManagerRatings.matches(pathContainer);
        boolean feedbackResourceMatch = feedbackResource.matches(pathContainer);
        boolean recommendationsMatch = recommendationsCollection.matches(pathContainer)
                || recommendationsSubpath.matches(pathContainer);
        boolean reportsCollectionMatch = reportsCollection.matches(pathContainer);
        boolean reportsMineMatch = reportsMine.matches(pathContainer);
        boolean reportStatusMatch = reportStatus.matches(pathContainer);

        boolean collection = usersCollection.matches(pathContainer);
        boolean resource = userResource.matches(pathContainer);
        boolean publicManagerProfileMatch = publicManagerProfile.matches(pathContainer);
        boolean publicManagerStatsMatch = publicManagerStats.matches(pathContainer);
        if (method == HttpMethod.GET && managerOwnTravels.matches(pathContainer)) {
            return Optional.of(Privilege.MANAGER_DASHBOARD_READ);
        }
        boolean roleChangeRequestsMatch = roleChangeRequests.matches(pathContainer);
        boolean roleChangeRequestApproveMatch = roleChangeRequestApprove.matches(pathContainer);
        boolean roleChangeRequestRejectMatch = roleChangeRequestReject.matches(pathContainer);
        boolean travelerRoleRequestMatch = travelerRoleRequest.matches(pathContainer);
        boolean paymentGatewayCollectionMatch = paymentGatewayCollection.matches(pathContainer);
        boolean paymentGatewayResourceMatch = paymentGatewayResource.matches(pathContainer);
        boolean paymentsCollectionMatch = paymentsCollection.matches(pathContainer);
        boolean paymentsSubpathMatch = paymentsSubpath.matches(pathContainer);
        boolean subscriptionsCollectionMatch = subscriptionsCollection.matches(pathContainer);
        boolean subscriptionMineMatch = subscriptionMine.matches(pathContainer);
        boolean subscriptionMineStatsMatch = subscriptionMineStats.matches(pathContainer);
        boolean subscriptionResourceMatch = subscriptionResource.matches(pathContainer);
        boolean subscriptionCancelMatch = subscriptionCancel.matches(pathContainer);
        boolean travelsCollectionMatch = travelsCollection.matches(pathContainer);
        boolean travelsSubpathMatch = travelsSubpath.matches(pathContainer);
        boolean travelSubscriptionsMatch = travelSubscriptions.matches(pathContainer);
        boolean reportsManagerCountMatch = reportsManagerCount.matches(pathContainer);

        if (managerPaypalEmail.matches(pathContainer)
                && (method == HttpMethod.GET || method == HttpMethod.PUT)) {
            return Optional.of(Privilege.MANAGER_DASHBOARD_READ);
        }
        if (paymentsEarnings.matches(pathContainer) && method == HttpMethod.GET) {
            return Optional.of(Privilege.MANAGER_DASHBOARD_READ);
        }
        if (paymentsPayouts.matches(pathContainer)
                && (method == HttpMethod.GET || method == HttpMethod.POST)) {
            return Optional.of(Privilege.MANAGER_DASHBOARD_READ);
        }
        if (adminPaymentsOverview.matches(pathContainer) && method == HttpMethod.GET) {
            return Optional.of(Privilege.PAYMENT_GATEWAY_READ);
        }
        if (adminTravelRankings.matches(pathContainer) && method == HttpMethod.GET) {
            return Optional.of(Privilege.PAYMENT_GATEWAY_READ);
        }
        // Feedback authorization
        if (method == HttpMethod.POST && feedbackTravelMatch) {
            return Optional.of(Privilege.FEEDBACK_CREATE);
        }

        if (method == HttpMethod.GET
                && publicManagerRatingsMatch) {
            return Optional.of(Privilege.MANAGER_PUBLIC_PAGE_READ);
        }

        if (method == HttpMethod.GET
                && (feedbackTravelMatch
                        || feedbackMineMatch
                        || feedbackManagerMatch
                        || feedbackAdminMatch)) {
            return Optional.of(Privilege.FEEDBACK_READ);
        }

        if (method == HttpMethod.GET && feedbackManagerTravelerMatch) {
            return Optional.of(Privilege.MANAGER_TRAVELERS_READ);
        }

        if (method == HttpMethod.DELETE && feedbackResourceMatch) {
            return Optional.of(Privilege.FEEDBACK_DELETE);
        }

        if (method == HttpMethod.GET && recommendationsMatch) {
            return Optional.of(Privilege.RECOMMENDATION_READ);
        }

        // Reports authorization
        if (reportsMineMatch && method == HttpMethod.GET) {
            return Optional.of(Privilege.REPORT_READ_OWN);
        }

        if (reportsCollectionMatch && method == HttpMethod.GET) {
            return Optional.of(Privilege.REPORT_READ);
        }

        if (reportsCollectionMatch && method == HttpMethod.POST) {
            return Optional.of(Privilege.REPORT_CREATE);
        }

        if (reportStatusMatch && method == HttpMethod.PATCH) {
            return Optional.of(Privilege.REPORT_UPDATE);
        }
        if (reportsManagerCountMatch && method == HttpMethod.GET) {
            return Optional.of(Privilege.REPORT_READ_MANAGER_COUNT);
        }

        if (roleChangeRequestsMatch && method == HttpMethod.GET) {
            return Optional.of(Privilege.ROLE_CHANGE_REQUEST_READ);
        }

        if ((roleChangeRequestApproveMatch || roleChangeRequestRejectMatch)
                && method == HttpMethod.POST) {
            return Optional.of(Privilege.ROLE_CHANGE_REQUEST_REVIEW);
        }

        if (travelerRoleRequestMatch && method == HttpMethod.GET) {
            return Optional.of(Privilege.ROLE_CHANGE_REQUEST_READ_OWN);
        }

        if (travelerRoleRequestMatch && method == HttpMethod.POST) {
            return Optional.of(Privilege.ROLE_CHANGE_REQUEST_CREATE);
        }

        if (method == HttpMethod.GET && (collection || resource)) {
            return Optional.of(Privilege.USER_READ_ALL);
        }

        if (method == HttpMethod.GET && (publicManagerProfileMatch || publicManagerStatsMatch)) {
            return Optional.of(Privilege.MANAGER_PUBLIC_PAGE_READ);
        }

        if (method == HttpMethod.POST && collection) {
            return Optional.of(Privilege.USER_CREATE);
        }

        if (method == HttpMethod.PUT && resource) {
            return Optional.of(Privilege.USER_UPDATE);
        }

        if (method == HttpMethod.DELETE && resource) {
            return Optional.of(Privilege.USER_DELETE);
        }

        if (method == HttpMethod.GET
                && (paymentGatewayCollectionMatch || paymentGatewayResourceMatch)) {
            return Optional.of(Privilege.PAYMENT_GATEWAY_READ);
        }

        if (method == HttpMethod.POST && paymentGatewayCollectionMatch) {
            return Optional.of(Privilege.PAYMENT_GATEWAY_CREATE);
        }

        if (method == HttpMethod.PUT && paymentGatewayResourceMatch) {
            return Optional.of(Privilege.PAYMENT_GATEWAY_UPDATE);
        }

        if (method == HttpMethod.DELETE && paymentGatewayResourceMatch) {
            return Optional.of(Privilege.PAYMENT_GATEWAY_DELETE);
        }

        // Traveler payments are separate from payment gateway configuration, which is
        // admin-only.
        if (paymentsCollectionMatch || paymentsSubpathMatch) {
            if (method == HttpMethod.GET) {
                return Optional.of(Privilege.PAYMENT_READ);
            }
            if (method == HttpMethod.POST) {
                return Optional.of(Privilege.PAYMENT_CREATE);
            }
        }

        if (subscriptionsCollectionMatch || subscriptionMineMatch || subscriptionMineStatsMatch
                || subscriptionResourceMatch) {
            if (method == HttpMethod.GET) {
                return Optional.of(Privilege.SUBSCRIPTION_READ);
            }
        }

        if (subscriptionCancelMatch && method == HttpMethod.POST) {
            return Optional.of(Privilege.SUBSCRIPTION_DELETE);
        }

        if (travelSubscriptionsMatch && method == HttpMethod.POST) {
            return Optional.of(Privilege.SUBSCRIPTION_CREATE);
        }

        if ((travelSubscriptionsMatch || travelSubscriberProfile.matches(pathContainer)) && method == HttpMethod.GET) {
            return Optional.of(Privilege.MANAGER_TRAVELERS_READ);
        }

        if (travelsCollectionMatch || travelsSubpathMatch) {
            if (method == HttpMethod.GET) {
                return Optional.of(Privilege.TRAVEL_READ);
            }
            if (method == HttpMethod.POST) {
                return Optional.of(path.endsWith("/cancel")
                        ? Privilege.TRAVEL_UPDATE
                        : Privilege.TRAVEL_CREATE);
            }
            if (method == HttpMethod.PUT || method == HttpMethod.PATCH) {
                return Optional.of(Privilege.TRAVEL_UPDATE);
            }
            if (method == HttpMethod.DELETE) {
                return Optional.of(Privilege.TRAVEL_DELETE);
            }

        }
        return Optional.empty();
    }
}
