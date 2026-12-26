package travel_plan.travel.security;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import travel_plan.travel.exceptions.ApiException;
import travel_plan.travel.model.Travel;

class TravelOwnerAuthorizationTest {

    @AfterEach
    void clearAuthentication() {
        org.springframework.security.core.context.SecurityContextHolder.clearContext();
    }

    @Test
    void allowsOwnerManagerAndAdminButRejectsOtherManagers() {
        Travel travel = new Travel();
        travel.setId(UUID.randomUUID());
        travel.setCreatedBy("manager-1");

        authenticate("manager-1", "ROLE_TRAVEL_MANAGER");
        TravelOwnerAuthorization.assertCanManage(travel);

        authenticate("manager-2", "ROLE_TRAVEL_MANAGER");
        assertThatThrownBy(() -> TravelOwnerAuthorization.assertCanManage(travel))
                .isInstanceOf(ApiException.class)
                .extracting("status")
                .isEqualTo(org.springframework.http.HttpStatus.FORBIDDEN);

        authenticate("admin-1", "ROLE_ADMIN");
        TravelOwnerAuthorization.assertCanManage(travel);
    }

    private static void authenticate(String userId, String role) {
        var authentication = new UsernamePasswordAuthenticationToken(
                userId, "test", List.of(new SimpleGrantedAuthority(role)));
        org.springframework.security.core.context.SecurityContextHolder.getContext()
                .setAuthentication(authentication);
    }
}