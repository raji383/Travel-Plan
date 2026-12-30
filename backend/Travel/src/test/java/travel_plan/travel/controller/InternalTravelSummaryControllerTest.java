package travel_plan.travel.controller;

import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import travel_plan.travel.client.SearchIndexingClient;
import travel_plan.travel.client.SearchServiceClient;
import travel_plan.travel.mapper.TravelMapper;
import travel_plan.travel.repository.DestinationRepository;
import travel_plan.travel.repository.MediaRepository;
import travel_plan.travel.repository.TravelRepository;
import travel_plan.travel.search.TravelIndexDocumentMapper;
import travel_plan.travel.security.InternalServiceAuthFilter;
import travel_plan.travel.service.TravelEventOutboxService;
import travel_plan.travel.service.TravelService;
import travel_plan.travel.service.SubscriptionService;
import travel_plan.travel.service.client.UserServiceFeignClient;

@ExtendWith(MockitoExtension.class)
class InternalTravelSummaryControllerTest {
    @Mock private TravelRepository travelRepository;
    @Mock private TravelMapper travelMapper;
    @Mock private MediaRepository mediaRepository;
    @Mock private DestinationRepository destinationRepository;
    @Mock private TravelIndexDocumentMapper travelIndexDocumentMapper;
    @Mock private SearchServiceClient searchServiceClient;
    @Mock private SearchIndexingClient searchIndexingClient;
    @Mock private TravelEventOutboxService travelEventOutboxService;
    @Mock private SubscriptionService subscriptionService;
    @Mock private UserServiceFeignClient userServiceClient;
    @InjectMocks private TravelService travelService;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new InternalTravelSummaryController(travelService))
                .addFilters(new InternalServiceAuthFilter("internal-test"))
                .build();
    }

    @Test
    void managerTravelIdsRequireInternalToken() throws Exception {
        when(travelRepository.findByCreatedBy("manager-1")).thenReturn(List.of());

        mockMvc.perform(get("/internal/travels/managers/manager-1/travel-ids")
                        .header("X-Internal-Token", "internal-test"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());

        mockMvc.perform(get("/internal/travels/managers/manager-1/travel-ids"))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(mediaRepository, destinationRepository);
    }

    @Test
    void managerTravelCleanupRequiresInternalToken() throws Exception {
        UUID managerId = UUID.randomUUID();

        mockMvc.perform(post("/internal/travels/managers/{managerId}/cleanup", managerId)
                        .header("X-Internal-Token", "internal-test"))
                .andExpect(status().isNoContent());
        verify(travelRepository).findByCreatedBy(managerId.toString());

        mockMvc.perform(post("/internal/travels/managers/{managerId}/cleanup", managerId))
                .andExpect(status().isUnauthorized());
    }
}
