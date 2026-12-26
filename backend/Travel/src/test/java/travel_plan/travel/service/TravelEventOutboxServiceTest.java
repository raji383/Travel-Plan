package travel_plan.travel.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;

import travel_plan.travel.dto.events.TravelDeletedEvent;
import travel_plan.travel.dto.events.TravelUpsertedEvent;
import travel_plan.travel.model.Activity;
import travel_plan.travel.model.Destination;
import travel_plan.travel.model.OutboxEvent;
import travel_plan.travel.model.Transportation;
import travel_plan.travel.model.Travel;
import travel_plan.travel.model.enums.OutboxStatus;
import travel_plan.travel.model.enums.TransportType;
import travel_plan.travel.model.enums.TravelStatus;
import travel_plan.travel.repository.OutboxEventRepository;

class TravelEventOutboxServiceTest {

    private final Instant now = Instant.parse("2026-01-10T12:00:00Z");
    private final Clock clock = Clock.fixed(now, ZoneOffset.UTC);
    private final ObjectMapper objectMapper = new ObjectMapper()
            .registerModule(new JavaTimeModule())
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
    private OutboxEventRepository outboxEventRepository;
    private TravelEventOutboxService service;

    @BeforeEach
    void setUp() {
        outboxEventRepository = mock(OutboxEventRepository.class);
        when(outboxEventRepository.save(any(OutboxEvent.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        service = new TravelEventOutboxService(outboxEventRepository, objectMapper, clock);
    }

    @Test
    void enqueueUpsertStoresCompleteSnapshotInOutbox() throws Exception {
        UUID travelId = UUID.randomUUID();
        Travel travel = publishedTravel(travelId);

        OutboxEvent outboxEvent = service.enqueueUpsert(travel);

        assertThat(outboxEvent.getEventId()).isNotNull();
        assertThat(outboxEvent.getAggregateId()).isEqualTo(travelId);
        assertThat(outboxEvent.getAggregateType()).isEqualTo(OutboxEvent.AGGREGATE_TYPE_TRAVEL);
        assertThat(outboxEvent.getEventType()).isEqualTo(OutboxEvent.EVENT_TYPE_UPSERTED);
        assertThat(outboxEvent.getStatus()).isEqualTo(OutboxStatus.PENDING);
        assertThat(outboxEvent.getCreatedAt()).isEqualTo(now);
        assertThat(outboxEvent.getAttempts()).isZero();
        assertThat(outboxEvent.getPublishedAt()).isNull();

        TravelUpsertedEvent payload = objectMapper.readValue(
                outboxEvent.getPayload(), TravelUpsertedEvent.class);
        assertThat(payload.eventId()).isEqualTo(outboxEvent.getEventId());
        assertThat(payload.eventType()).isEqualTo("TRAVEL_UPSERTED");
        assertThat(payload.occurredAt()).isEqualTo(now);
        assertThat(payload.travelId()).isEqualTo(travelId);
        assertThat(payload.title()).isEqualTo("Atlas Tour");
        assertThat(payload.status()).isEqualTo("PUBLISHED");
        assertThat(payload.startDate()).isEqualTo(LocalDate.of(2026, 2, 1));
        assertThat(payload.endDate()).isEqualTo(LocalDate.of(2026, 2, 5));
        assertThat(payload.finalPrice()).isEqualByComparingTo("90.00");
        assertThat(payload.currency()).isEqualTo("MAD");
        assertThat(payload.durationDays()).isEqualTo(5);
        assertThat(payload.destinations()).hasSize(2);

        var first = payload.destinations().get(0);
        assertThat(first.city()).isEqualTo("Rabat");
        assertThat(first.country()).isEqualTo("Morocco");
        assertThat(first.position()).isZero();
        assertThat(first.activities()).singleElement().satisfies(activity -> {
            assertThat(activity.name()).isEqualTo("Museum");
            assertThat(activity.price()).isEqualByComparingTo("10.00");
            assertThat(activity.optional()).isFalse();
        });

        var second = payload.destinations().get(1);
        assertThat(second.city()).isEqualTo("Fez");
        assertThat(second.position()).isEqualTo(1);
        assertThat(second.activities()).singleElement().satisfies(activity -> {
            assertThat(activity.name()).isEqualTo("Guide");
            assertThat(activity.optional()).isTrue();
        });
        assertThat(payload.transportTypes()).containsExactly("FLIGHT", "BUS");
    }

    @Test
    void enqueueDeleteStoresDeleteEventWithTravelId() throws Exception {
        UUID travelId = UUID.randomUUID();

        OutboxEvent outboxEvent = service.enqueueDelete(travelId);

        assertThat(outboxEvent.getEventType()).isEqualTo(OutboxEvent.EVENT_TYPE_DELETED);
        assertThat(outboxEvent.getAggregateId()).isEqualTo(travelId);
        assertThat(outboxEvent.getStatus()).isEqualTo(OutboxStatus.PENDING);
        assertThat(outboxEvent.getCreatedAt()).isEqualTo(now);

        TravelDeletedEvent payload = objectMapper.readValue(
                outboxEvent.getPayload(), TravelDeletedEvent.class);
        assertThat(payload.eventId()).isEqualTo(outboxEvent.getEventId());
        assertThat(payload.eventType()).isEqualTo("TRAVEL_DELETED");
        assertThat(payload.occurredAt()).isEqualTo(now);
        assertThat(payload.travelId()).isEqualTo(travelId);
    }

    @Test
    void snapshotIsNullSafeForMinimalTravel() throws Exception {
        UUID travelId = UUID.randomUUID();
        Travel travel = new Travel();
        travel.setId(travelId);
        travel.setTitle("Minimal");
        travel.setDestinations(null);
        travel.setTransportations(null);

        OutboxEvent outboxEvent = service.enqueueUpsert(travel);

        TravelUpsertedEvent payload = objectMapper.readValue(
                outboxEvent.getPayload(), TravelUpsertedEvent.class);
        assertThat(payload.travelId()).isEqualTo(travelId);
        assertThat(payload.status()).isEqualTo("DRAFT");
        assertThat(payload.finalPrice()).isNull();
        assertThat(payload.durationDays()).isZero();
        assertThat(payload.destinations()).isEmpty();
        assertThat(payload.transportTypes()).isEmpty();
    }

    @Test
    void rejectsUnpersistedTravelAndMissingDeleteId() {
        assertThatThrownBy(() -> service.enqueueUpsert(null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.enqueueUpsert(new Travel()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.enqueueDelete(null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private static Travel publishedTravel(UUID travelId) {
        Travel travel = new Travel();
        travel.setId(travelId);
        travel.setTitle("Atlas Tour");
        travel.setStatus(TravelStatus.PUBLISHED);
        travel.setStartDate(LocalDate.of(2026, 2, 1));
        travel.setEndDate(LocalDate.of(2026, 2, 5));
        travel.setBasePrice(new BigDecimal("100.00"));
        travel.setDiscountPercent(BigDecimal.TEN);
        travel.setCurrency("MAD");

        Destination rabat = new Destination();
        rabat.setCity("Rabat");
        rabat.setCountry("Morocco");
        rabat.setPosition(0);
        Activity museum = new Activity();
        museum.setName("Museum");
        museum.setPrice(new BigDecimal("10.00"));
        museum.setOptional(false);
        rabat.addActivity(museum);

        Destination fez = new Destination();
        fez.setCity("Fez");
        fez.setCountry("Morocco");
        fez.setPosition(1);
        Activity guide = new Activity();
        guide.setName("Guide");
        guide.setPrice(new BigDecimal("20.00"));
        guide.setOptional(true);
        fez.addActivity(guide);

        List<Destination> destinations = new ArrayList<>();
        destinations.add(fez);
        destinations.add(rabat);
        travel.setDestinations(destinations);

        Transportation flight = new Transportation();
        flight.setType(TransportType.FLIGHT);
        Transportation bus = new Transportation();
        bus.setType(TransportType.BUS);
        Transportation secondFlight = new Transportation();
        secondFlight.setType(TransportType.FLIGHT);
        travel.setTransportations(List.of(flight, bus, secondFlight));
        return travel;
    }
}
