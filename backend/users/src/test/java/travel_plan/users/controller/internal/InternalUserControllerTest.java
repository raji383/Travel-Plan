package travel_plan.users.controller.internal;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import travel_plan.users.dto.response.PaypalEmailResponse;
import travel_plan.users.dto.response.UserResponse;
import travel_plan.users.exception.GlobalExceptionHandler;
import travel_plan.users.service.UsersService;

@ExtendWith(MockitoExtension.class)
class InternalUserControllerTest {

    private static final UUID USER_ID = UUID.fromString("514e931c-4c35-4d7f-9afd-72a3cf94573a");
    private static final String TOKEN = "shared-secret";

    @Mock
    private UsersService usersService;

    private InternalUserController controller;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        controller = new InternalUserController(usersService);
        ReflectionTestUtils.setField(controller, "internalToken", TOKEN);
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void returnsPaypalEmailForValidInternalToken() throws Exception {
        when(usersService.getPaypalEmail(USER_ID))
                .thenReturn(new PaypalEmailResponse(USER_ID, "manager@example.test"));

        mockMvc.perform(get("/internal/users/{id}/paypal-email", USER_ID)
                .header("X-Internal-Token", TOKEN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value(USER_ID.toString()))
                .andExpect(jsonPath("$.paypalEmail").value("manager@example.test"));

        verify(usersService).getPaypalEmail(USER_ID);
    }

    @Test
    void rejectsMissingOrInvalidInternalToken() throws Exception {
        mockMvc.perform(get("/internal/users/{id}/paypal-email", USER_ID))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/internal/users/{id}/paypal-email", USER_ID)
                .header("X-Internal-Token", "wrong-token"))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(usersService);
    }

    @Test
    void rejectsRequestsWhenInternalTokenIsNotConfigured() throws Exception {
        ReflectionTestUtils.setField(controller, "internalToken", " ");

        mockMvc.perform(get("/internal/users/{id}/paypal-email", USER_ID)
                .header("X-Internal-Token", TOKEN))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(usersService);
    }

    @Test
    void returnsSafeTravelerSummaryForValidInternalToken() throws Exception {
        when(usersService.getUser(USER_ID)).thenReturn(new UserResponse(USER_ID, "Taylor", "taylor@example.test", "TRAVELER", null, null, true));

        mockMvc.perform(get("/internal/users/{id}/summary", USER_ID).header("X-Internal-Token", TOKEN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("Taylor"))
                .andExpect(jsonPath("$.email").value("taylor@example.test"));
        verify(usersService).getUser(USER_ID);
    }

    @Test
    void rejectsSummaryRequestsWithoutValidConfiguredInternalToken() throws Exception {
        mockMvc.perform(get("/internal/users/{id}/summary", USER_ID))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/internal/users/{id}/summary", USER_ID)
                .header("X-Internal-Token", "wrong-token"))
                .andExpect(status().isUnauthorized());

        ReflectionTestUtils.setField(controller, "internalToken", " ");
        mockMvc.perform(get("/internal/users/{id}/summary", USER_ID)
                .header("X-Internal-Token", TOKEN))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(usersService);
    }
}
