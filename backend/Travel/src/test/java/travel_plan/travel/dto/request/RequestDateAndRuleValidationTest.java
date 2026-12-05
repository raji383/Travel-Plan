package travel_plan.travel.dto.request;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

import org.junit.jupiter.api.Test;

import travel_plan.travel.model.enums.TransportType;

class RequestDateAndRuleValidationTest {

    @Test
    void accommodationRequestsRequireCheckoutAfterCheckinWhenBothDatesArePresent() {
        assertThat(new CreateAccommodationRequest("Hotel", null, date(1), date(2), BigDecimal.ZERO)
                .isValidCheckOutDate()).isTrue();
        assertThat(new CreateAccommodationRequest("Hotel", null, date(2), date(2), BigDecimal.ZERO)
                .isValidCheckOutDate()).isFalse();
        assertThat(new UpdateAccommodationRequest("Hotel", null, date(2), null, BigDecimal.ZERO)
                .isValidCheckOutDate()).isTrue();
    }

    @Test
    void optionalActivitiesNeedAPositivePrice() {
        assertThat(new CreateActivityRequest("Tour", null, null, BigDecimal.ZERO, false)
                .isValidOptionalPrice()).isTrue();
        assertThat(new CreateActivityRequest("Tour", null, null, BigDecimal.ONE, true)
                .isValidOptionalPrice()).isTrue();
        assertThat(new UpdateActivityRequest("Tour", null, null, BigDecimal.ZERO, true)
                .isValidOptionalPrice()).isFalse();
    }

    @Test
    void destinationAndTravelRequestsRejectReversedDateRanges() {
        assertThat(new CreateDestinationRequest("Rabat", "Morocco", date(1), date(1), 0)
                .isValidDateRange()).isTrue();
        assertThat(new UpdateDestinationRequest("Rabat", "Morocco", date(2), date(1), 0)
                .isValidDateRange()).isFalse();
        assertThat(new CreateTravelRequest("Trip", null, date(2), date(1), BigDecimal.ONE, null)
                .isDateRangeValid()).isFalse();
        assertThat(new UpdateTravelRequest("Trip", null, date(1), date(2), BigDecimal.ONE)
                .isDateRangeValid()).isTrue();
    }

    @Test
    void transportationRequestsValidateTimesAndDistinctLocations() {
        var create = new CreateTransportationRequest(TransportType.FLIGHT, "RABAT", "CASABLANCA",
                time(2), time(3), BigDecimal.ONE);
        assertThat(create.isValidTimeRange()).isTrue();
        assertThat(create.isValidLocations()).isTrue();

        var invalidUpdate = new UpdateTransportationRequest(TransportType.FLIGHT, "Rabat", " RABAT ",
                time(3), time(2), BigDecimal.ONE);
        assertThat(invalidUpdate.isValidTimeRange()).isFalse();
        assertThat(invalidUpdate.isValidLocations()).isFalse();

        var missingTimes = new CreateTransportationRequest(TransportType.BUS, "Rabat", "Fez",
                null, null, BigDecimal.ZERO);
        assertThat(missingTimes.isValidTimeRange()).isTrue();
    }

    private LocalDate date(int day) {
        return LocalDate.of(2026, 1, day);
    }

    private LocalDateTime time(int day) {
        return date(day).atTime(12, 0);
    }
}
