package travel_plan.travel.controller;

import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import travel_plan.travel.client.SearchIndexingClient;
import travel_plan.travel.client.SearchServiceClient;
import travel_plan.travel.exceptions.GlobalExceptionHandler;
import travel_plan.travel.mapper.TravelMapper;
import travel_plan.travel.model.Travel;
import travel_plan.travel.repository.DestinationRepository;
import travel_plan.travel.repository.MediaRepository;
import travel_plan.travel.repository.TravelRepository;
import travel_plan.travel.search.TravelIndexDocumentMapper;
import travel_plan.travel.security.GatewayHeaderAuthFilter;
import travel_plan.travel.service.TravelService;

@ExtendWith(MockitoExtension.class)
class TravelControllerManagerSecurityTest {

    private static final String ENDPOINT = "/api/travels/internal/managers/{managerId}/travels";

    @Mock
    private TravelRepository travelRepository;

    @Mock
    private TravelMapper travelMapper;

    @Mock
    private MediaRepository mediaRepository;

    @Mock
    private DestinationRepository destinationRepository;

    @Mock
    private TravelIndexDocumentMapper travelIndexDocumentMapper;

    @Mock
    private SearchServiceClient searchServiceClient;

    @Mock
    private SearchIndexingClient searchIndexingClient;

    @InjectMocks
    private TravelService travelService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        SecurityContextHolder.clearContext();
        mockMvc = MockMvcBuilders.standaloneSetup(new TravelController(travelService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .addFilters(new GatewayHeaderAuthFilter("gateway-test"))
                .build();
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void managerCanRetrieveOwnTravelIds() throws Exception {
        UUID firstId = UUID.randomUUID();
        UUID secondId = UUID.randomUUID();
        when(travelRepository.findByCreatedBy("manager-1"))
                .thenReturn(List.of(travel(firstId), travel(secondId)));

        mockMvc.perform(get(ENDPOINT, "manager-1")
                        .header("X-Authenticated-User-Id", "manager-1")
                        .header("X-Authenticated-Role", "TRAVEL_MANAGER")
                        .header("X-Internal-Gateway-Secret", "gateway-test"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0]").value(firstId.toString()))
                .andExpect(jsonPath("$[1]").value(secondId.toString()));
    }

    @Test
    void managerCannotRetrieveAnotherManagersTravelIds() throws Exception {
        mockMvc.perform(get(ENDPOINT, "manager-2")
                        .header("X-Authenticated-User-Id", "manager-1")
                        .header("X-Authenticated-Role", "TRAVEL_MANAGER")
                        .header("X-Internal-Gateway-Secret", "gateway-test"))
                .andExpect(status().isForbidden());

        verifyNoInteractions(travelRepository);
    }

    @Test
    void travelerCannotRetrieveManagerTravelIds() throws Exception {
        mockMvc.perform(get(ENDPOINT, "traveler-1")
                        .header("X-Authenticated-User-Id", "traveler-1")
                        .header("X-Authenticated-Role", "TRAVELER")
                        .header("X-Internal-Gateway-Secret", "gateway-test"))
                .andExpect(status().isForbidden());

        verifyNoInteractions(travelRepository);
    }

    @Test
    void adminCannotRetrieveManagerTravelIds() throws Exception {
        mockMvc.perform(get(ENDPOINT, "admin-1")
                        .header("X-Authenticated-User-Id", "admin-1")
                        .header("X-Authenticated-Role", "ADMIN")
                        .header("X-Internal-Gateway-Secret", "gateway-test"))
                .andExpect(status().isForbidden());

        verifyNoInteractions(travelRepository);
    }

    @Test
    void unauthenticatedRequestCannotRetrieveManagerTravelIds() throws Exception {
        mockMvc.perform(get(ENDPOINT, "manager-1"))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(travelRepository);
    }

    private Travel travel(UUID id) {
        Travel travel = new Travel();
        travel.setId(id);
        travel.setTitle("Trip");
        travel.setStartDate(LocalDate.of(2026, 1, 1));
        travel.setEndDate(LocalDate.of(2026, 1, 2));
        travel.setBasePrice(BigDecimal.valueOf(100));
        return travel;
    }
}
