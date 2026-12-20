package travel_plan.users.controller.admin;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import travel_plan.users.dto.request.CreateUserRequest;
import travel_plan.users.dto.request.UpdateUserRequest;
import travel_plan.users.dto.response.RoleChangeRequestResponse;
import travel_plan.users.dto.response.UserResponse;
import travel_plan.users.exception.GlobalExceptionHandler;
import travel_plan.users.model.RoleChangeRequest;
import travel_plan.users.service.RoleChangeRequestService;
import travel_plan.users.service.UsersService;

@ExtendWith(MockitoExtension.class)
class AdminActionTest {

    @Mock
    private UsersService usersService;

    @Mock
    private RoleChangeRequestService roleChangeRequestService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new AdminAction(usersService, roleChangeRequestService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void userManagement_requiresAdminRole() throws Exception {
        mockMvc.perform(get("/api/users"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("Admin access required"));

        mockMvc.perform(get("/api/users").header("X-Authenticated-Role", "TRAVELER"))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/users/role-requests").header("X-Authenticated-Role", "TRAVELER"))
                .andExpect(status().isForbidden());

        verifyNoInteractions(usersService);
        verifyNoInteractions(roleChangeRequestService);
    }

    @Test
    void adminCanUseUserCrudEndpoints() throws Exception {
        UUID id = UUID.randomUUID();
        UserResponse response = new UserResponse(id, "reda", "reda@test.com", "TRAVELER", null, null, true);
        when(usersService.getAllUsers()).thenReturn(List.of(response));
        when(usersService.getUser(id)).thenReturn(response);
        when(usersService.createUser(any(CreateUserRequest.class))).thenReturn(response);
        when(usersService.updateUser(eq(id), any(UpdateUserRequest.class))).thenReturn(response);
        String roleHeader = "X-Authenticated-Role";

        mockMvc.perform(get("/api/users").header(roleHeader, "ADMIN"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(id.toString()));

        mockMvc.perform(get("/api/users/{id}", id).header(roleHeader, "ADMIN"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("reda"));

        mockMvc.perform(post("/api/users")
                .header(roleHeader, "ADMIN")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"username":"reda","email":"reda@test.com","password":"Passw0rd!","confirmPassword":"Passw0rd!"}
                        """))
                .andExpect(status().isCreated());

        mockMvc.perform(put("/api/users/{id}", id)
                .header(roleHeader, "ADMIN")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"username":"reda","email":"reda@test.com"}
                        """))
                .andExpect(status().isOk());

        String authenticatedIdHeader = "X-Authenticated-User-Id";
        mockMvc.perform(delete("/api/users/{id}", id)
                .header(roleHeader, "ADMIN")
                .header(authenticatedIdHeader, UUID.randomUUID().toString()))
                .andExpect(status().isNoContent());

        // Deactivate/reactivate assertions are disabled with their controller routes.
    }

    @Test
    void adminCanReviewRoleChangeRequests() throws Exception {
        UUID requestId = UUID.randomUUID();
        UUID travelerId = UUID.randomUUID();
        RoleChangeRequestResponse response = new RoleChangeRequestResponse(
                requestId, travelerId, "Ada", "Lovelace", "ada@test.com",
                RoleChangeRequest.Status.APPROVED, Instant.EPOCH, Instant.EPOCH);
        when(roleChangeRequestService.getAll()).thenReturn(List.of(response));
        when(roleChangeRequestService.review(requestId, true)).thenReturn(response);
        String roleHeader = "X-Authenticated-Role";

        mockMvc.perform(get("/api/users/role-requests").header(roleHeader, "ADMIN"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(requestId.toString()));

        mockMvc.perform(post("/api/users/role-requests/{id}/approve", requestId)
                .header(roleHeader, "ADMIN"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"));

        verify(roleChangeRequestService).getAll();
        verify(roleChangeRequestService).review(requestId, true);
    }
}
