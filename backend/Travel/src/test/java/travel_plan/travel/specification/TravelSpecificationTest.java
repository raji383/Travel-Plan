package travel_plan.travel.specification;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

import travel_plan.travel.model.Accommodation;
import travel_plan.travel.model.Activity;
import travel_plan.travel.model.Destination;
import travel_plan.travel.model.Travel;
import travel_plan.travel.model.Transportation;
import travel_plan.travel.model.enums.TransportType;
import travel_plan.travel.model.enums.TravelStatus;
import travel_plan.travel.repository.TravelRepository;

@DataJpaTest
class TravelSpecificationTest {

    @Autowired
    private TravelRepository travelRepository;

    @Autowired
    private EntityManager entityManager;

    @BeforeEach
    void clearTravels() {
        travelRepository.deleteAll();
    }

    @Test
    void searchesEveryIndexedTextFieldCaseInsensitively() {
        Travel travel = travel("Coastal journey", "A relaxing itinerary", TravelStatus.PUBLISHED,
                LocalDate.of(2026, 8, 1), LocalDate.of(2026, 8, 10), TransportType.FLIGHT);
        Destination destination = destination(travel, "CityNeedle", "CountryNeedle");
        destination.addActivity(activity("ActivityNeedle", "ActivityDescriptionNeedle"));
        destination.addAccommodation(accommodation("HotelNeedle", "AccommodationAddressNeedle"));
        travel.getTransportations().get(0).setOrigin("OriginNeedle");
        travel.getTransportations().get(0).setDestination("TransportDestinationNeedle");
        travelRepository.saveAndFlush(travel);

        for (String keyword : List.of(
                "coastal", "ITINERARY", "cityneedle", "COUNTRYneedle", "originneedle",
                "transportdestinationneedle", "flight", "activityneedle",
                "activitydescriptionneedle", "hotelneedle", "accommodationaddressneedle")) {
            assertThat(search(keyword))
                    .as("search for %s", keyword)
                    .containsExactly(travel);
        }
    }

    @Test
    void treatsSqlLikeWildcardsAsLiteralSearchCharacters() {
        Travel percentMatch = travel("Trip 100% Coast", "Percent fixture", TravelStatus.PUBLISHED,
                LocalDate.of(2026, 8, 1), LocalDate.of(2026, 8, 10), TransportType.BUS);
        Travel wildcardOnlyMatch = travel("Trip 100 degrees", "Wildcard fixture", TravelStatus.PUBLISHED,
                LocalDate.of(2026, 8, 1), LocalDate.of(2026, 8, 10), TransportType.BUS);
        travelRepository.saveAllAndFlush(List.of(percentMatch, wildcardOnlyMatch));

        assertThat(search("100% Coast")).containsExactly(percentMatch);
    }

    @Test
    void composesStatusDateAndTransportFiltersWithStableCreatedAtPagination() {
        Travel newest = travel("Newest matching trip", null, TravelStatus.PUBLISHED,
                LocalDate.of(2026, 8, 1), LocalDate.of(2026, 8, 20), TransportType.FLIGHT);
        Travel oldest = travel("Oldest matching trip", null, TravelStatus.PUBLISHED,
                LocalDate.of(2026, 8, 10), LocalDate.of(2026, 8, 30), TransportType.FLIGHT);
        Travel wrongStatus = travel("Draft trip", null, TravelStatus.DRAFT,
                LocalDate.of(2026, 8, 1), LocalDate.of(2026, 8, 30), TransportType.FLIGHT);
        Travel wrongTransport = travel("Bus trip", null, TravelStatus.PUBLISHED,
                LocalDate.of(2026, 8, 1), LocalDate.of(2026, 8, 30), TransportType.BUS);
        travelRepository.saveAllAndFlush(List.of(newest, oldest, wrongStatus, wrongTransport));
        setCreatedAt(newest, Instant.parse("2026-07-04T00:00:00Z"));
        setCreatedAt(oldest, Instant.parse("2026-07-03T00:00:00Z"));
        setCreatedAt(wrongStatus, Instant.parse("2026-07-06T00:00:00Z"));
        setCreatedAt(wrongTransport, Instant.parse("2026-07-05T00:00:00Z"));
        entityManager.flush();
        entityManager.clear();

        var filters = TravelSpecification.<Travel>hasStatus(TravelStatus.PUBLISHED)
                .and(TravelSpecification.startsAfterOrOn(LocalDate.of(2026, 8, 15)))
                .and(TravelSpecification.endsBeforeOrOn(LocalDate.of(2026, 8, 25)))
                .and(TravelSpecification.hasTransportType(TransportType.FLIGHT));
        PageRequest firstPage = PageRequest.of(0, 1, Sort.by(Sort.Direction.DESC, "createdAt"));
        PageRequest secondPage = PageRequest.of(1, 1, Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<Travel> first = travelRepository.findAll(filters, firstPage);
        Page<Travel> second = travelRepository.findAll(filters, secondPage);

        assertThat(first.getTotalElements()).isEqualTo(2);
        assertThat(first.getContent()).extracting(Travel::getId).containsExactly(newest.getId());
        assertThat(second.getContent()).extracting(Travel::getId).containsExactly(oldest.getId());
    }

    private List<Travel> search(String keyword) {
        return travelRepository.findAll(TravelSpecification.hasKeyword(keyword),
                Sort.by(Sort.Direction.DESC, "createdAt"));
    }

    private void setCreatedAt(Travel travel, Instant createdAt) {
        entityManager.createNativeQuery("update travel set created_at = ? where id = ?")
                .setParameter(1, createdAt)
                .setParameter(2, travel.getId())
                .executeUpdate();
    }

    private Travel travel(
            String title,
            String description,
            TravelStatus status,
            LocalDate startDate,
            LocalDate endDate,
            TransportType type) {
        Travel travel = new Travel();
        travel.setTitle(title);
        travel.setDescription(description);
        travel.setStartDate(startDate);
        travel.setEndDate(endDate);
        travel.setBasePrice(BigDecimal.valueOf(100));
        travel.setDiscountPercent(BigDecimal.ZERO);
        travel.setStatus(status);
        Transportation transportation = new Transportation();
        transportation.setType(type);
        transportation.setOrigin("origin");
        transportation.setDestination("destination");
        transportation.setPrice(BigDecimal.TEN);
        travel.addTransportation(transportation);
        return travel;
    }

    private Destination destination(Travel travel, String city, String country) {
        Destination destination = new Destination();
        destination.setCity(city);
        destination.setCountry(country);
        destination.setPosition(0);
        travel.addDestination(destination);
        return destination;
    }

    private Activity activity(String name, String description) {
        Activity activity = new Activity();
        activity.setName(name);
        activity.setDescription(description);
        activity.setPrice(BigDecimal.ONE);
        return activity;
    }

    private Accommodation accommodation(String name, String address) {
        Accommodation accommodation = new Accommodation();
        accommodation.setName(name);
        accommodation.setAddress(address);
        accommodation.setPrice(BigDecimal.ONE);
        return accommodation;
    }
}
