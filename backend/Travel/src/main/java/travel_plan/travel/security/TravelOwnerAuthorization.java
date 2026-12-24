package travel_plan.travel.security;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import travel_plan.travel.exceptions.ApiException;
import travel_plan.travel.model.Travel;

public class TravelOwnerAuthorization {

    public static void assertCanManage(Travel travel) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()) {
            return;
        }

        if (authentication.getAuthorities().stream()
                .anyMatch(authority -> authority.getAuthority().equals("ROLE_ADMIN"))) {
            return;
        }

        boolean manager = authentication.getAuthorities().stream()
                .anyMatch(authority -> authority.getAuthority().equals("ROLE_TRAVEL_MANAGER"));
        if (manager && authentication.getName().equals(travel.getCreatedBy())) {
            return;
        }

        throw ApiException.forbidden("Not your travel");
    }
}