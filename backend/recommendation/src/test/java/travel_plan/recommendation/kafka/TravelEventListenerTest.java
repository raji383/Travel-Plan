package travel_plan.recommendation.kafka;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;

import travel_plan.recommendation.dto.events.TravelDeletedEvent;
import travel_plan.recommendation.dto.events.TravelUpsertedEvent;
import travel_plan.recommendation.service.TravelGraphService;

class TravelEventListenerTest {

    private final ObjectMapper objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());
    private final TravelGraphService graphService = mock(TravelGraphService.class);
    private final TravelEventListener listener =
            new TravelEventListener(objectMapper, graphService);

    @Test
    void handlesTravelUpsertedEvents() throws Exception {
        UUID travelId = UUID.randomUUID();
        TravelUpsertedEvent event = new TravelUpsertedEvent(
                UUID.randomUUID(),
                "TRAVEL_UPSERTED",
                Instant.now(),
                travelId,
                "Trip",
                "PUBLISHED",
                LocalDate.now().plusDays(1),
                LocalDate.now().plusDays(3),
                new BigDecimal("100.00"),
                "MAD",
                3,
                List.of(new TravelUpsertedEvent.DestinationData(
                        "Rabat", "Morocco", 1, List.of(
                        new TravelUpsertedEvent.ActivityData(
                                "Museum", BigDecimal.TEN, false)))),
                List.of("BUS"));

        listener.onTravelEvent(objectMapper.writeValueAsString(event));

        verify(graphService).upsertTravel(any(TravelUpsertedEvent.class));
    }

    @Test
    void handlesTravelDeletedEvents() throws Exception {
        TravelDeletedEvent event = new TravelDeletedEvent(
                UUID.randomUUID(),
                "TRAVEL_DELETED",
                Instant.now(),
                UUID.randomUUID());

        listener.onTravelEvent(objectMapper.writeValueAsString(event));

        verify(graphService).deleteTravel(any(TravelDeletedEvent.class));
    }

    @Test
    void rejectsMalformedAndUnsupportedEventsForDeadLetterHandling() {
        assertThatThrownBy(() -> listener.onTravelEvent("not-json"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Malformed");

        assertThatThrownBy(() -> listener.onTravelEvent("{\"eventType\":\"UNKNOWN\"}"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Unsupported");

        assertThatThrownBy(() -> listener.onTravelEvent(""))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Empty");

        verify(graphService, never()).upsertTravel(any());
        verify(graphService, never()).deleteTravel(any());
    }

    @Test
    void rejectsInvalidEventStructureForDeadLetterHandling() {
        assertThatThrownBy(() -> listener.onTravelEvent(
                "{\"eventType\":\"TRAVEL_UPSERTED\",\"travelId\":\"not-a-uuid\"}"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Invalid");
    }

    @Test
    void rethrowsTransientGraphFailuresForRetry() throws Exception {
        TravelUpsertedEvent event = new TravelUpsertedEvent(
                UUID.randomUUID(), "TRAVEL_UPSERTED", Instant.now(), UUID.randomUUID(),
                "Trip", "PUBLISHED", null, null, null, "MAD", 3,
                List.of(), List.of());
        doThrow(new RuntimeException("neo4j down")).when(graphService).upsertTravel(any());

        assertThatThrownBy(() -> listener.onTravelEvent(objectMapper.writeValueAsString(event)))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("neo4j down");
    }
}
