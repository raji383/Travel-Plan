package travel_plan.travel.search;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import travel_plan.travel.model.Accommodation;
import travel_plan.travel.model.Activity;
import travel_plan.travel.model.Destination;
import travel_plan.travel.model.Travel;
import travel_plan.travel.model.Transportation;
import travel_plan.travel.model.enums.TravelStatus;
import travel_plan.travel.model.enums.TransportType;

class TravelIndexDocumentMapperTest {

    private final TravelIndexDocumentMapper mapper = new TravelIndexDocumentMapper();

    @Test
    void toDocumentReturnsNullForNullTravel() {
        assertThat(mapper.toDocument(null)).isNull();
    }

    @Test
    void toDocumentHandlesNullStatusAndNullCollections() {
        Travel travel = travel(null);
        travel.setDestinations(null);
        travel.setTransportations(null);

        TravelIndexDocument document = mapper.toDocument(travel);

        assertThat(document.getId()).isEqualTo(travel.getId());
        assertThat(document.getTitle()).isEqualTo("Trip");
        assertThat(document.getDescription()).isEqualTo("Description");
        assertThat(document.getStatus()).isNull();
        assertThat(document.getStartDate()).isEqualTo(travel.getStartDate());
        assertThat(document.getEndDate()).isEqualTo(travel.getEndDate());
        assertThat(document.getBasePrice()).isEqualByComparingTo("100");
        assertThat(document.getDiscountPercent()).isEqualByComparingTo("10");
        assertThat(document.getFinalPrice()).isEqualByComparingTo("90.00");
        assertThat(document.getCurrency()).isEqualTo("MAD");
        assertThat(document.getCreatedAt()).isEqualTo(travel.getCreatedAt());
        assertThat(document.getDestinationCities()).isEmpty();
        assertThat(document.getDestinationCountries()).isEmpty();
        assertThat(document.getDestinationIds()).isEmpty();
        assertThat(document.getTransportTypes()).isEmpty();
        assertThat(document.getTransportOrigins()).isEmpty();
        assertThat(document.getTransportDestinations()).isEmpty();
        assertThat(document.getActivityNames()).isEmpty();
        assertThat(document.getActivityDescriptions()).isEmpty();
        assertThat(document.getAccommodationNames()).isEmpty();
        assertThat(document.getAccommodationAddresses()).isEmpty();
    }

    @Test
    void toDocumentMapsNestedEntitiesAndFiltersNullValues() {
        UUID destinationId = UUID.randomUUID();
        Travel travel = travel(TravelStatus.PUBLISHED);

        Destination destination = new Destination();
        destination.setId(destinationId);
        destination.setCity("Rabat");
        destination.setCountry("Morocco");
        Activity activity = new Activity();
        activity.setName("Guided tour");
        activity.setDescription("Historic medina");
        Activity namelessActivity = new Activity();
        Accommodation accommodation = new Accommodation();
        accommodation.setName("Hotel");
        accommodation.setAddress("Downtown");
        Accommodation addresslessAccommodation = new Accommodation();
        destination.setActivities(Arrays.asList(null, activity, namelessActivity));
        destination.setAccommodations(Arrays.asList(null, accommodation, addresslessAccommodation));
        travel.setDestinations(Arrays.asList(null, destination));

        Transportation transportation = new Transportation();
        transportation.setType(TransportType.FLIGHT);
        transportation.setOrigin("Casablanca");
        transportation.setDestination("Rabat");
        Transportation incompleteTransportation = new Transportation();
        travel.setTransportations(Arrays.asList(null, transportation, incompleteTransportation));

        TravelIndexDocument document = mapper.toDocument(travel);

        assertThat(document.getStatus()).isEqualTo("PUBLISHED");
        assertThat(document.getDestinationCities()).containsExactly("Rabat");
        assertThat(document.getDestinationCountries()).containsExactly("Morocco");
        assertThat(document.getDestinationIds()).containsExactly(destinationId);
        assertThat(document.getTransportTypes()).containsExactly("FLIGHT");
        assertThat(document.getTransportOrigins()).containsExactly("Casablanca");
        assertThat(document.getTransportDestinations()).containsExactly("Rabat");
        assertThat(document.getActivityNames()).containsExactly("Guided tour");
        assertThat(document.getActivityDescriptions()).containsExactly("Historic medina");
        assertThat(document.getAccommodationNames()).containsExactly("Hotel");
        assertThat(document.getAccommodationAddresses()).containsExactly("Downtown");
    }

    private static Travel travel(TravelStatus status) {
        Travel travel = new Travel();
        travel.setId(UUID.randomUUID());
        travel.setTitle("Trip");
        travel.setDescription("Description");
        travel.setStatus(status);
        travel.setStartDate(LocalDate.of(2026, 1, 1));
        travel.setEndDate(LocalDate.of(2026, 1, 10));
        travel.setBasePrice(BigDecimal.TEN.multiply(BigDecimal.TEN));
        travel.setDiscountPercent(BigDecimal.TEN);
        travel.setCurrency("MAD");
        travel.setCreatedAt(Instant.parse("2026-01-01T10:00:00Z"));
        travel.setDestinations(List.of());
        travel.setTransportations(List.of());
        return travel;
    }
}
