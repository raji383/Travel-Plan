package travel_plan.users.controller.auth;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import travel_plan.users.dto.request.LoginRequest;
import travel_plan.users.dto.response.LoginResponse;
import travel_plan.users.dto.response.UserResponse;
import travel_plan.users.exception.ApiException;
import travel_plan.users.exception.GlobalExceptionHandler;
import travel_plan.users.service.AuthService;
import java.util.UUID;

/**
 * Standalone MockMvc test: exercises AuthController, Bean Validation and
 * GlobalExceptionHandler together, without starting Spring or a database.
 */
@ExtendWith(MockitoExtension.class)
class AuthControllerTest {

        private static final String VALID_REGISTER = """
                        {"username":"reda","email":"reda@test.com","password":"Passw0rd!","confirmPassword":"Passw0rd!","lastName":"User","phone":"555-0100"}
                        """;

        private static final String VALID_LOGIN = """
                        {"username":"reda","password":"Passw0rd!"}
                        """;

        @Mock
        private AuthService authService;

        private MockMvc mockMvc;

        @BeforeEach
        void setUp() {
                mockMvc = MockMvcBuilders.standaloneSetup(new AuthController(authService))
                                .setControllerAdvice(new GlobalExceptionHandler())
                                .build();
        }

        // @Test
        // void register_returns201WithTheCreatedUser() throws Exception {
        //         when(authService.register(any(RegisterRequest.class)))
        //                         .thenReturn(new UserResponse(
        //                                         UUID.randomUUID(), "reda", "reda@test.com", "USER", "User", "555-0100",
        //                                         true));

        //         mockMvc.perform(post("/api/auth/register")
        //                         .contentType(MediaType.APPLICATION_JSON)
        //                         .content(VALID_REGISTER))
        //                         .andExpect(status().isCreated())
        //                         .andExpect(jsonPath("$.username").value("reda"))
        //                         .andExpect(jsonPath("$.email").value("reda@test.com"))
        //                         .andExpect(jsonPath("$.role").value("USER"))
        //                         .andExpect(jsonPath("$.lastName").value("User"))
        //                         .andExpect(jsonPath("$.phone").value("555-0100"))
        //                         .andExpect(jsonPath("$.password").doesNotExist());
        // }

        // Disabled while the registration endpoint is commented out.
        // @Test
        // void register_returns400WithAllValidationMessagesForAnInvalidBody() throws Exception {
        //         String invalid = """
        //                         {"username":"ab","email":"not-an-email","password":"short","confirmPassword":"","lastName":"","phone":" "}
        //                         """;
        //
        //         mockMvc.perform(post("/api/auth/register")
        //                         .contentType(MediaType.APPLICATION_JSON)
        //                         .content(invalid))
        //                         .andExpect(status().isBadRequest())
        //                         .andExpect(jsonPath("$.status").value("BAD_REQUEST"))
        //                         .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
        //
        //         verifyNoInteractions(authService);
        // }

        // @Test
        // void register_returns409WhenTheServiceReportsAConflict() throws Exception {
        //         when(authService.register(any(RegisterRequest.class)))
        //                         .thenThrow(ApiException.conflict("Username is already taken"));

        //         mockMvc.perform(post("/api/auth/register")
        //                         .contentType(MediaType.APPLICATION_JSON)
        //                         .content(VALID_REGISTER))
        //                         .andExpect(status().isConflict())
        //                         .andExpect(jsonPath("$.code").value("CONFLICT"))
        //                         .andExpect(jsonPath("$.message").value("Username is already taken"));
        // }

        @Test
        void login_returns200WithTheToken() throws Exception {
                when(authService.login(any(LoginRequest.class))).thenReturn(new LoginResponse("jwt-token"));

                mockMvc.perform(post("/api/auth/login")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(VALID_LOGIN))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.token").value("jwt-token"));
        }

        @Test
        void login_returns401WhenCredentialsAreWrong() throws Exception {
                when(authService.login(any(LoginRequest.class)))
                                .thenThrow(ApiException.unauthorized("Invalid username or password"));

                mockMvc.perform(post("/api/auth/login")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(VALID_LOGIN))
                                .andExpect(status().isUnauthorized())
                                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"))
                                .andExpect(jsonPath("$.message").value("Invalid username or password"));
        }

        @Test
        void login_returns400WhenThePasswordIsTooShort() throws Exception {
                String invalid = """
                                {"username":"reda","password":"short"}
                                """;

                mockMvc.perform(post("/api/auth/login")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(invalid))
                                .andExpect(status().isBadRequest())
                                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));

                verifyNoInteractions(authService);
        }

        @Test
        void getMe_returnsTheAuthenticatedUser() throws Exception {
                UUID userId = UUID.randomUUID();
                when(authService.getCurrentUser(userId))
                                .thenReturn(new UserResponse(userId, "reda", "reda@test.com", "USER", null, null,
                                                true));

                mockMvc.perform(get("/api/auth/me")
                                .header("X-Authenticated-User-Id", userId.toString()))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.id").value(userId.toString()))
                                .andExpect(jsonPath("$.username").value("reda"))
                                .andExpect(jsonPath("$.email").value("reda@test.com"))
                                .andExpect(jsonPath("$.enabled").value(true))
                                .andExpect(jsonPath("$.password").doesNotExist());
        }
}