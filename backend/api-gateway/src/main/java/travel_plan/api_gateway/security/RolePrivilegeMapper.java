package travel_plan.api_gateway.security;

import java.util.Map;
import java.util.Set;

import org.springframework.stereotype.Component;

import travel_plan.api_gateway.model.Privilege;

@Component
public class RolePrivilegeMapper {

    private static final Map<String, Set<Privilege>> ROLE_PRIVILEGES = Map.of(
            "ADMIN", Set.of(
                    Privilege.USER_READ_ALL,
                    Privilege.USER_CREATE,
                    Privilege.USER_UPDATE,
                    Privilege.USER_DELETE,
                    Privilege.PAYMENT_GATEWAY_READ,
                    Privilege.PAYMENT_GATEWAY_CREATE,
                    Privilege.PAYMENT_GATEWAY_UPDATE,
                    Privilege.PAYMENT_GATEWAY_DELETE,
                    Privilege.TRAVEL_CREATE,
                    Privilege.TRAVEL_READ,
                    Privilege.TRAVEL_DELETE,
                    Privilege.TRAVEL_UPDATE

            ),
            "USER", Set.of());

    public boolean hasPrivilege(String role, Privilege privilege) {
        if (role == null || privilege == null) {
            return false;
        }

        return ROLE_PRIVILEGES
                .getOrDefault(role.toUpperCase(), Set.of())
                .contains(privilege);
    }
}