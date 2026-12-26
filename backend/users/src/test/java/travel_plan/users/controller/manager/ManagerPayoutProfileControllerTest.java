package travel_plan.users.controller.manager;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import travel_plan.users.dto.response.PaypalEmailResponse;
import travel_plan.users.exception.GlobalExceptionHandler;
import travel_plan.users.service.UsersService;

@ExtendWith(MockitoExtension.class)
class ManagerPayoutProfileControllerTest {

    private static final UUID USER_ID = UUID.fromString("514e931c-4c35-4d7f-9afd-72a3cf94573a");

    @Mock
    private UsersService usersService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new ManagerPayoutProfileController(usersService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void allowsManagerAndAdminToReadAndUpdatePaypalEmail() throws Exception {
        when(usersService.getPaypalEmail(USER_ID))
                .thenReturn(new PaypalEmailResponse(USER_ID, "manager@example.test"));
        when(usersService.updatePaypalEmail(USER_ID, "manager@example.test"))
                .thenReturn(new PaypalEmailResponse(USER_ID, "manager@example.test"));

        mockMvc.perform(get("/api/users/me/paypal-email")
                .header("X-Authenticated-User-Id", USER_ID)
                .header("X-Authenticated-Role", "TRAVEL_MANAGER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value(USER_ID.toString()))
                .andExpect(jsonPath("$.paypalEmail").value("manager@example.test"));

        mockMvc.perform(put("/api/users/me/paypal-email")
                .header("X-Authenticated-User-Id", USER_ID)
                .header("X-Authenticated-Role", "ADMIN")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"paypalEmail\":\"manager@example.test\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paypalEmail").value("manager@example.test"));

        verify(usersService).getPaypalEmail(USER_ID);
        verify(usersService).updatePaypalEmail(USER_ID, "manager@example.test");
    }

    @Test
    void rejectsOtherRoles() throws Exception {
        mockMvc.perform(get("/api/users/me/paypal-email")
                .header("X-Authenticated-User-Id", USER_ID)
                .header("X-Authenticated-Role", "TRAVELER"))
                .andExpect(status().isForbidden());

        verifyNoInteractions(usersService);
    }
}