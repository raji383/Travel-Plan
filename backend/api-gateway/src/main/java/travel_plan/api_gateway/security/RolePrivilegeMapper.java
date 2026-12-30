package travel_plan.api_gateway.security;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import org.springframework.stereotype.Component;

import travel_plan.api_gateway.model.Privilege;
import travel_plan.api_gateway.model.Role;

@Component
public class RolePrivilegeMapper {

        private static final Set<Privilege> TRAVELER_PRIVILEGES = EnumSet.of(
                        Privilege.TRAVEL_READ,
                        Privilege.SUBSCRIPTION_CREATE,
                        Privilege.SUBSCRIPTION_READ,
                        Privilege.SUBSCRIPTION_DELETE,
                        Privilege.PAYMENT_CREATE,
                        Privilege.PAYMENT_READ,
                        Privilege.FEEDBACK_CREATE,
                        Privilege.FEEDBACK_READ,
                        Privilege.RECOMMENDATION_READ);

        private static final Set<Privilege> MANAGER_PRIVILEGES = EnumSet.of(
                        Privilege.TRAVEL_CREATE,
                        Privilege.TRAVEL_UPDATE,
                        Privilege.TRAVEL_DELETE,
                        Privilege.MANAGER_DASHBOARD_READ,
                        Privilege.MANAGER_TRAVELERS_READ,
                        Privilege.FEEDBACK_READ,
                        Privilege.ANALYTICS_READ,
                        Privilege.REPORT_READ_MANAGER_COUNT);

        private static final Set<Privilege> PUBLIC_MANAGER_PAGE_PRIVILEGES = EnumSet.of(
                        Privilege.MANAGER_PUBLIC_PAGE_READ);

        private static final Set<Privilege> TRAVELER_ROLE_REQUEST_PRIVILEGES = EnumSet.of(
                        Privilege.ROLE_CHANGE_REQUEST_CREATE,
                        Privilege.ROLE_CHANGE_REQUEST_READ_OWN);

        private static final Set<Privilege> TRAVELER_REPORT_PRIVILEGES = EnumSet.of(
                        Privilege.REPORT_CREATE,
                        Privilege.REPORT_READ_OWN);
        private static final Map<Role, Set<Privilege>> ROLE_PRIVILEGES = Map.of(
                        Role.ADMIN, EnumSet.allOf(Privilege.class),
                        Role.TRAVELER, combine(
                                        TRAVELER_PRIVILEGES,
                                        combine(TRAVELER_REPORT_PRIVILEGES, combine(
                                                        TRAVELER_ROLE_REQUEST_PRIVILEGES,
                                                        PUBLIC_MANAGER_PAGE_PRIVILEGES))),

                        Role.TRAVEL_MANAGER, combine(
                                        TRAVELER_PRIVILEGES,
                                        combine(TRAVELER_REPORT_PRIVILEGES,
                                                        combine(MANAGER_PRIVILEGES, PUBLIC_MANAGER_PAGE_PRIVILEGES))));

        private static Set<Privilege> combine(
                        Set<Privilege> first,
                        Set<Privilege> second) {
                Set<Privilege> result = EnumSet.copyOf(first);
                result.addAll(second);
                return Collections.unmodifiableSet(result);
        }

        public boolean hasPrivilege(String role, Privilege privilege) {
                if (role == null || privilege == null) {
                        return false;
                }

                Role parsedRole;
                try {
                        parsedRole = Role.valueOf(role.trim().toUpperCase(Locale.ROOT));
                } catch (IllegalArgumentException exception) {
                        return false;
                }

                return ROLE_PRIVILEGES.getOrDefault(parsedRole, Set.of()).contains(privilege);
        }
}
