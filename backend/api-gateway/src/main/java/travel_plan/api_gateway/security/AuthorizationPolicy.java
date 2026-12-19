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

    private final PathPattern usersCollection = PathPatternParser.defaultInstance.parse("/api/users");

    private final PathPattern userResource = PathPatternParser.defaultInstance.parse("/api/users/{id}");

    private final PathPattern paymentGatewayCollection = PathPatternParser.defaultInstance
            .parse("/api/payment-gateway");

    private final PathPattern paymentGatewayResource = PathPatternParser.defaultInstance
            .parse("/api/payment-gateway/{id}");
    private final PathPattern paymentsCollection = PathPatternParser.defaultInstance.parse("/api/payments");
    private final PathPattern paymentsSubpath = PathPatternParser.defaultInstance.parse("/api/payments/{*segments}");
    private final PathPattern travelsCollection = PathPatternParser.defaultInstance.parse("/api/travels");
    private final PathPattern travelsSubpath = PathPatternParser.defaultInstance.parse("/api/travels/{*segments}");

    public boolean isProtectedAdministrationPath(String path) {
        return path.equals("/api/users")
                || path.startsWith("/api/users/")
                || path.equals("/api/payment-gateway")
                || path.startsWith("/api/payment-gateway/")
                || path.equals("/api/payments")
                || path.startsWith("/api/payments/")
                || path.equals("/api/travels")
                || path.startsWith("/api/travels/");
    }

    public Optional<Privilege> requiredPrivilege(
            HttpMethod method,
            String path) {
        PathContainer pathContainer = PathContainer.parsePath(path);

        boolean collection = usersCollection.matches(pathContainer);
        boolean resource = userResource.matches(pathContainer);
        boolean paymentGatewayCollectionMatch = paymentGatewayCollection.matches(pathContainer);
        boolean paymentGatewayResourceMatch = paymentGatewayResource.matches(pathContainer);
        boolean paymentsCollectionMatch = paymentsCollection.matches(pathContainer);
        boolean paymentsSubpathMatch = paymentsSubpath.matches(pathContainer);
        boolean travelsCollectionMatch = travelsCollection.matches(pathContainer);
        boolean travelsSubpathMatch = travelsSubpath.matches(pathContainer);
        if (method == HttpMethod.GET && (collection || resource)) {
            return Optional.of(Privilege.USER_READ_ALL);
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

        // Traveler payments are separate from payment gateway configuration, which is admin-only.
        if (paymentsCollectionMatch || paymentsSubpathMatch) {
            if (method == HttpMethod.GET) {
                return Optional.of(Privilege.PAYMENT_READ);
            }
            if (method == HttpMethod.POST) {
                return Optional.of(Privilege.PAYMENT_CREATE);
            }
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
