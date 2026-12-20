package travel_plan.users.controller.traveler;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import travel_plan.users.dto.response.RoleChangeRequestResponse;
import travel_plan.users.exception.GlobalExceptionHandler;
import travel_plan.users.model.RoleChangeRequest;
import travel_plan.users.service.RoleChangeRequestService;

@ExtendWith(MockitoExtension.class)
class TravelerControllerTest {

    @Mock
    private RoleChangeRequestService service;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new TravelerController(service))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void travelerCanSubmitAndReadTheirRoleRequest() throws Exception {
        UUID userId = UUID.randomUUID();
        RoleChangeRequestResponse response = new RoleChangeRequestResponse(
                UUID.randomUUID(), userId, "Ada", "Lovelace", "ada@test.com",
                RoleChangeRequest.Status.PENDING, Instant.EPOCH, null);
        when(service.submit(userId)).thenReturn(response);
        when(service.getMine(userId)).thenReturn(response);

        mockMvc.perform(post("/api/traveler/role-request")
                .header("X-Authenticated-User-Id", userId)
                .header("X-Authenticated-Role", "TRAVELER"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING"));

        mockMvc.perform(get("/api/traveler/role-request")
                .header("X-Authenticated-User-Id", userId)
                .header("X-Authenticated-Role", "TRAVELER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.travelerId").value(userId.toString()));

        verify(service).submit(userId);
        verify(service).getMine(userId);
    }

    @Test
    void nonTravelerCannotSubmitOrReadRoleRequest() throws Exception {
        UUID userId = UUID.randomUUID();

        mockMvc.perform(post("/api/traveler/role-request")
                .header("X-Authenticated-User-Id", userId)
                .header("X-Authenticated-Role", "TRAVEL_MANAGER"))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/traveler/role-request")
                .header("X-Authenticated-User-Id", userId)
                .header("X-Authenticated-Role", "ADMIN"))
                .andExpect(status().isForbidden());

        verifyNoInteractions(service);
    }
}
