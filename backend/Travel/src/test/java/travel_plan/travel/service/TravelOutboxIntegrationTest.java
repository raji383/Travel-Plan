package travel_plan.travel.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import com.fasterxml.jackson.databind.ObjectMapper;

import travel_plan.travel.client.SearchIndexingClient;
import travel_plan.travel.dto.events.TravelDeletedEvent;
import travel_plan.travel.dto.events.TravelUpsertedEvent;
import travel_plan.travel.dto.request.CreateTravelRequest;
import travel_plan.travel.dto.request.UpdateTravelRequest;
import travel_plan.travel.model.Activity;
import travel_plan.travel.model.Destination;
import travel_plan.travel.model.OutboxEvent;
import travel_plan.travel.model.Transportation;
import travel_plan.travel.model.Travel;
import travel_plan.travel.model.enums.OutboxStatus;
import travel_plan.travel.model.enums.TransportType;
import travel_plan.travel.model.enums.TravelStatus;
import travel_plan.travel.repository.OutboxEventRepository;
import travel_plan.travel.repository.TravelRepository;
import travel_plan.travel.service.client.UserPaypalEmailResponse;
import travel_plan.travel.service.client.UserServiceFeignClient;

@SpringBootTest(properties = {
        "INTERNAL_TOKEN=test-internal-token",
        "travel.payment-release-outbox.enabled=false",
        "travel.recommendation-outbox.enabled=false",
        "travel.recommendation-outbox.backfill-enabled=false"
})
class TravelOutboxIntegrationTest {

    private static final String ADMIN_ID = UUID.randomUUID().toString();

    @Autowired
    private TravelService travelService;
    @Autowired
    private TravelRepository travelRepository;
    @Autowired
    private OutboxEventRepository outboxEventRepository;
    @Autowired
    private TravelOutboxBackfillService backfillService;
    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private SearchIndexingClient searchIndexingClient;
    @MockBean
    private UserServiceFeignClient userServiceClient;

    @BeforeEach
    void setUp() {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                ADMIN_ID, null, List.of(new SimpleGrantedAuthority("ROLE_ADMIN"))));
        when(userServiceClient.getPaypalEmail(UUID.fromString(ADMIN_ID)))
                .thenReturn(new UserPaypalEmailResponse(
                        UUID.fromString(ADMIN_ID), "manager@example.com"));
        outboxEventRepository.deleteAll();
        travelRepository.deleteAll();
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void travelCreationGeneratesOutboxEvent() throws Exception {
        var response = travelService.create(new CreateTravelRequest(
                "Atlas Tour", "Description",
                LocalDate.of(2026, 2, 1), LocalDate.of(2026, 2, 5),
                new BigDecimal("500.00"), null), ADMIN_ID);

        List<OutboxEvent> events = outboxEventRepository.findAll();
        assertThat(events).hasSize(2);
        OutboxEvent outbox = events.get(0);
        assertThat(outbox.getEventType()).isEqualTo(OutboxEvent.EVENT_TYPE_UPSERTED);
        assertThat(outbox.getAggregateId()).isEqualTo(response.id());
        assertThat(outbox.getStatus()).isEqualTo(OutboxStatus.PENDING);
        assertThat(outbox.getCreatedAt()).isNotNull();

        TravelUpsertedEvent payload = objectMapper.readValue(
                outbox.getPayload(), TravelUpsertedEvent.class);
        assertThat(payload.eventId()).isEqualTo(outbox.getEventId());
        assertThat(payload.eventType()).isEqualTo("TRAVEL_UPSERTED");
        assertThat(payload.travelId()).isEqualTo(response.id());
        assertThat(payload.title()).isEqualTo("Atlas Tour");
        assertThat(payload.status()).isEqualTo("DRAFT");
        assertThat(payload.startDate()).isEqualTo(LocalDate.of(2026, 2, 1));
        assertThat(payload.endDate()).isEqualTo(LocalDate.of(2026, 2, 5));
        assertThat(payload.finalPrice()).isEqualByComparingTo("500.00");
        assertThat(payload.currency()).isEqualTo("MAD");
        assertThat(payload.durationDays()).isEqualTo(5);
        assertThat(events).extracting(OutboxEvent::getEventType)
                .contains(OutboxEvent.EVENT_TYPE_INDEX_UPSERTED);
        verify(searchIndexingClient).indexTravel(eq(response.id()), any());
    }

    @Test
    void travelUpdateGeneratesUpdatedSnapshotWithNestedAttributes() throws Exception {
        Travel existing = new Travel();
        existing.setTitle("Old title");
        existing.setDescription("Old description");
        existing.setStartDate(LocalDate.of(2026, 3, 1));
        existing.setEndDate(LocalDate.of(2026, 3, 4));
        existing.setBasePrice(new BigDecimal("1000.00"));
        existing.setDiscountPercent(BigDecimal.ZERO);
        existing.setCurrency("MAD");
        existing.setStatus(TravelStatus.DRAFT);
        existing.setCreatedBy("manager-1");

        Destination destination = new Destination();
        destination.setCity("Rabat");
        destination.setCountry("Morocco");
        destination.setPosition(0);
        Activity activity = new Activity();
        activity.setName("Museum");
        activity.setPrice(new BigDecimal("50.00"));
        activity.setOptional(false);
        destination.addActivity(activity);
        existing.addDestination(destination);

        Transportation transportation = new Transportation();
        transportation.setType(TransportType.TRAIN);
        transportation.setOrigin("Rabat");
        transportation.setDestination("Fez");
        transportation.setPrice(BigDecimal.TEN);
        existing.addTransportation(transportation);

        Travel saved = travelRepository.saveAndFlush(existing);

        travelService.update(saved.getId().toString(), new UpdateTravelRequest(
                "Updated title", "Updated description",
                LocalDate.of(2026, 3, 2), LocalDate.of(2026, 3, 7),
                new BigDecimal("1200.00")), "admin-2");

        List<OutboxEvent> events = outboxEventRepository.findAll();
        assertThat(events).hasSize(2);
        OutboxEvent outbox = events.get(0);
        assertThat(outbox.getEventType()).isEqualTo(OutboxEvent.EVENT_TYPE_UPSERTED);
        assertThat(outbox.getAggregateId()).isEqualTo(saved.getId());

        TravelUpsertedEvent payload = objectMapper.readValue(
                outbox.getPayload(), TravelUpsertedEvent.class);
        assertThat(payload.title()).isEqualTo("Updated title");
        assertThat(payload.startDate()).isEqualTo(LocalDate.of(2026, 3, 2));
        assertThat(payload.endDate()).isEqualTo(LocalDate.of(2026, 3, 7));
        assertThat(payload.finalPrice()).isEqualByComparingTo("1200.00");
        assertThat(payload.durationDays()).isEqualTo(6);
        assertThat(payload.destinations()).singleElement().satisfies(d -> {
            assertThat(d.city()).isEqualTo("Rabat");
            assertThat(d.country()).isEqualTo("Morocco");
            assertThat(d.activities()).singleElement().satisfies(a ->
                    assertThat(a.name()).isEqualTo("Museum"));
        });
        assertThat(payload.transportTypes()).containsExactly("TRAIN");
        assertThat(events).extracting(OutboxEvent::getEventType)
                .contains(OutboxEvent.EVENT_TYPE_INDEX_UPSERTED);
    }

    @Test
    void travelDeletionGeneratesDeleteEvent() throws Exception {
        Travel draft = new Travel();
        draft.setTitle("Draft to delete");
        draft.setStartDate(LocalDate.of(2026, 4, 1));
        draft.setEndDate(LocalDate.of(2026, 4, 3));
        draft.setBasePrice(new BigDecimal("100.00"));
        draft.setStatus(TravelStatus.DRAFT);
        draft.setCreatedBy("manager-1");
        Travel saved = travelRepository.saveAndFlush(draft);

        travelService.deleteTravel(saved.getId());

        assertThat(travelRepository.findById(saved.getId())).isEmpty();
        List<OutboxEvent> events = outboxEventRepository.findAll();
        assertThat(events).hasSize(2);
        OutboxEvent outbox = events.get(0);
        assertThat(outbox.getEventType()).isEqualTo(OutboxEvent.EVENT_TYPE_DELETED);
        assertThat(outbox.getAggregateId()).isEqualTo(saved.getId());

        TravelDeletedEvent payload = objectMapper.readValue(
                outbox.getPayload(), TravelDeletedEvent.class);
        assertThat(payload.eventId()).isEqualTo(outbox.getEventId());
        assertThat(payload.travelId()).isEqualTo(saved.getId());
        assertThat(events).extracting(OutboxEvent::getEventType)
                .contains(OutboxEvent.EVENT_TYPE_INDEX_DELETED);
        verify(searchIndexingClient).deleteTravelFromIndex(saved.getId());
    }

    @Test
    void businessChangeAndOutboxInsertStillPersistsWhenIndexingDelegatedToOutbox() {
        // Search indexing is now performed asynchronously through the transactional
        // outbox (search-index topic), so an indexing service failure no longer rolls
        // back a valid travel modification.
        travelService.create(new CreateTravelRequest(
                "Persisted trip", "Description",
                LocalDate.of(2026, 2, 1), LocalDate.of(2026, 2, 5),
                new BigDecimal("500.00"), null), ADMIN_ID);

        assertThat(travelRepository.count()).isEqualTo(1);
        List<OutboxEvent> events = outboxEventRepository.findAll();
        assertThat(events).hasSize(2); // travel upsert + search index upsert
        assertThat(events).extracting(OutboxEvent::getEventType)
                .contains(OutboxEvent.EVENT_TYPE_UPSERTED,
                        OutboxEvent.EVENT_TYPE_INDEX_UPSERTED);
    }

    @Test
    void backfillPublishesExistingTravelsIdempotently() throws Exception {
        Travel existing = new Travel();
        existing.setTitle("Pre-outbox trip");
        existing.setStartDate(LocalDate.of(2026, 5, 1));
        existing.setEndDate(LocalDate.of(2026, 5, 3));
        existing.setBasePrice(new BigDecimal("300.00"));
        existing.setDiscountPercent(BigDecimal.ZERO);
        existing.setCurrency("MAD");
        existing.setStatus(TravelStatus.PUBLISHED);
        existing.setCreatedBy("manager-1");
        Destination destination = new Destination();
        destination.setCity("Rabat");
        destination.setCountry("Morocco");
        destination.setPosition(0);
        existing.addDestination(destination);
        Travel saved = travelRepository.saveAndFlush(existing);
        assertThat(outboxEventRepository.count()).isZero();

        int firstRun = backfillService.backfillExistingTravels();
        int secondRun = backfillService.backfillExistingTravels();

        assertThat(firstRun).isEqualTo(1);
        assertThat(secondRun).isZero();
        List<OutboxEvent> events = outboxEventRepository.findAll();
        assertThat(events).hasSize(2);
        assertThat(events).extracting(OutboxEvent::getEventType)
                .contains(OutboxEvent.EVENT_TYPE_UPSERTED,
                        OutboxEvent.EVENT_TYPE_INDEX_UPSERTED);
        OutboxEvent outbox = events.get(0);
        assertThat(outbox.getEventType()).isEqualTo(OutboxEvent.EVENT_TYPE_UPSERTED);
        assertThat(outbox.getAggregateId()).isEqualTo(saved.getId());
        TravelUpsertedEvent payload = objectMapper.readValue(
                outbox.getPayload(), TravelUpsertedEvent.class);
        assertThat(payload.travelId()).isEqualTo(saved.getId());
        assertThat(payload.title()).isEqualTo("Pre-outbox trip");
        assertThat(payload.status()).isEqualTo("PUBLISHED");
        assertThat(payload.destinations()).singleElement().satisfies(d ->
                assertThat(d.city()).isEqualTo("Rabat"));

        // A travel that already has an upsert event is not enqueued again.
        travelService.create(new CreateTravelRequest(
                "New trip", null,
                LocalDate.of(2026, 6, 1), LocalDate.of(2026, 6, 2),
                new BigDecimal("100.00"), null), ADMIN_ID);
        assertThat(backfillService.backfillExistingTravels()).isZero();
    }
}
