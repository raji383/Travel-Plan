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

    private final PathPattern usersCollection =
        PathPatternParser.defaultInstance.parse("/api/users");

    private final PathPattern userResource =
        PathPatternParser.defaultInstance.parse("/api/users/{id}");

    public boolean isUsersAdminPath(String path) {
        return path.equals("/api/users")
            || path.startsWith("/api/users/");
    }

    public Optional<Privilege> requiredPrivilege(
        HttpMethod method,
        String path
    ) {
        PathContainer pathContainer = PathContainer.parsePath(path);

        boolean collection = usersCollection.matches(pathContainer);
        boolean resource = userResource.matches(pathContainer);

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

        return Optional.empty();
    }
}