package travel_plan.recommendation.controller;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import travel_plan.recommendation.dto.response.PopularDestinationResponse;
import travel_plan.recommendation.dto.response.RecommendationResponse;
import travel_plan.recommendation.dto.response.TravelHistoryResponse;
import travel_plan.recommendation.security.GatewayHeaderAuthFilter;
import travel_plan.recommendation.security.SecurityConfig;
import travel_plan.recommendation.service.RecommendationService;
import travel_plan.recommendation.service.TravelGraphService;

@WebMvcTest(RecommendationController.class)
@Import({SecurityConfig.class, GatewayHeaderAuthFilter.class})
@TestPropertySource(properties = "recommendation.gateway-secret=test-gateway-secret")
class RecommendationControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private RecommendationService recommendationService;

    @MockBean
    private TravelGraphService travelGraphService;

    @Test
    void requiresAuthentication() throws Exception {
        mockMvc.perform(get("/api/recommendations"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void returnsRecommendationsForAuthenticatedUser() throws Exception {
        UUID travelId = UUID.randomUUID();
        when(recommendationService.getRecommendations(5)).thenReturn(List.of(
                new RecommendationResponse(
                        travelId,
                        "Atlas Escape",
                        LocalDate.of(2027, 1, 1),
                        LocalDate.of(2027, 1, 5),
                        5,
                        new BigDecimal("950.00"),
                        "MAD",
                        List.of("Marrakech"),
                        List.of("Morocco"),
                        List.of("Hiking"),
                        List.of("BUS"),
                        12.5,
                        List.of("Matches your destination interest: Marrakech"))));

        mockMvc.perform(get("/api/recommendations")
                        .param("limit", "5")
                        .header("X-Authenticated-User-Id", "traveler-1")
                        .header("X-Authenticated-Role", "TRAVELER")
                        .header("X-Internal-Gateway-Secret", "test-gateway-secret"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].travelId").value(travelId.toString()))
                .andExpect(jsonPath("$[0].title").value("Atlas Escape"))
                .andExpect(jsonPath("$[0].score").value(12.5))
                .andExpect(jsonPath("$[0].reasons[0]")
                        .value("Matches your destination interest: Marrakech"));
    }

    @Test
    void usesDefaultLimit() throws Exception {
        when(recommendationService.getRecommendations(10)).thenReturn(List.of());

        mockMvc.perform(get("/api/recommendations")
                        .header("X-Authenticated-User-Id", "traveler-1")
                        .header("X-Authenticated-Role", "TRAVELER")
                        .header("X-Internal-Gateway-Secret", "test-gateway-secret"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$").isEmpty());
    }

    @Test
    void rejectsOutOfRangeLimit() throws Exception {
        mockMvc.perform(get("/api/recommendations")
                        .param("limit", "0")
                        .header("X-Authenticated-User-Id", "traveler-1")
                        .header("X-Authenticated-Role", "TRAVELER")
                        .header("X-Internal-Gateway-Secret", "test-gateway-secret"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(get("/api/recommendations")
                        .param("limit", "51")
                        .header("X-Authenticated-User-Id", "traveler-1")
                        .header("X-Authenticated-Role", "TRAVELER")
                        .header("X-Internal-Gateway-Secret", "test-gateway-secret"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void returnsTravelHistory() throws Exception {
        UUID travelId = UUID.randomUUID();
        UUID subscriptionId = UUID.randomUUID();
        when(recommendationService.getHistory()).thenReturn(List.of(
                new TravelHistoryResponse(
                        travelId,
                        subscriptionId,
                        "Old Trip",
                        "CONFIRMED",
                        null,
                        null,
                        LocalDate.of(2026, 1, 1),
                        LocalDate.of(2026, 1, 5),
                        5,
                        "Loved it")));

        mockMvc.perform(get("/api/recommendations/history")
                        .header("X-Authenticated-User-Id", "traveler-1")
                        .header("X-Authenticated-Role", "TRAVELER")
                        .header("X-Internal-Gateway-Secret", "test-gateway-secret"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].travelId").value(travelId.toString()))
                .andExpect(jsonPath("$[0].subscriptionId").value(subscriptionId.toString()))
                .andExpect(jsonPath("$[0].title").value("Old Trip"))
                .andExpect(jsonPath("$[0].rating").value(5));
    }

    @Test
    void returnsPopularDestinations() throws Exception {
        when(travelGraphService.getPopularDestinations()).thenReturn(List.of(
                new PopularDestinationResponse("Rabat", 4),
                new PopularDestinationResponse("Fez", 2)));

        mockMvc.perform(get("/api/recommendations/destinations/popular")
                        .header("X-Authenticated-User-Id", "traveler-1")
                        .header("X-Authenticated-Role", "TRAVELER")
                        .header("X-Internal-Gateway-Secret", "test-gateway-secret"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$[0].name").value("Rabat"))
                .andExpect(jsonPath("$[0].total").value(4));
    }
}
