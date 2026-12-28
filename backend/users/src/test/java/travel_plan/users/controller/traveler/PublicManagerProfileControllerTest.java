package travel_plan.users.controller.traveler;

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
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import travel_plan.users.dto.response.PublicManagerProfileResponse;
import travel_plan.users.exception.GlobalExceptionHandler;
import travel_plan.users.service.PublicManagerProfileService;

@ExtendWith(MockitoExtension.class)
class PublicManagerProfileControllerTest {
    @Mock private PublicManagerProfileService service;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new PublicManagerProfileController(service))
                .setControllerAdvice(new GlobalExceptionHandler()).build();
    }

    @Test
    void responseContainsOnlyPublicNameAndIdFields() throws Exception {
        UUID id = UUID.randomUUID();
        when(service.getProfile(id)).thenReturn(new PublicManagerProfileResponse(id, "Morgan", "Lee"));

        mockMvc.perform(get("/api/users/{id}/public-profile", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id.toString()))
                .andExpect(jsonPath("$.firstName").value("Morgan"))
                .andExpect(jsonPath("$.lastName").value("Lee"))
                .andExpect(jsonPath("$.email").doesNotExist())
                .andExpect(jsonPath("$.phone").doesNotExist())
                .andExpect(jsonPath("$.paypalEmail").doesNotExist());
    }
}
