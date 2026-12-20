
package travel_plan.travel.search.mapper;

import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;

import org.springframework.stereotype.Component;

import travel_plan.travel.model.Destination;
import travel_plan.travel.model.Travel;
import travel_plan.travel.search.document.TravelDocument;

@Component
public class TravelDocumentMapper {

    public TravelDocument toDocument(Travel travel) {
        if (travel == null) {
            return null;
        }

        TravelDocument document = new TravelDocument();

        // Main travel information
        document.setId(travel.getId());
        document.setTitle(travel.getTitle());
        document.setDescription(travel.getDescription());

        document.setStatus(
                travel.getStatus() != null
                        ? travel.getStatus().name()
                        : null
        );

        document.setStartDate(travel.getStartDate());
        document.setEndDate(travel.getEndDate());

        document.setBasePrice(travel.getBasePrice());
        document.setDiscountPercent(travel.getDiscountPercent());
        document.setFinalPrice(travel.getFinalPrice());
        document.setCurrency(travel.getCurrency());
        document.setCreatedAt(travel.getCreatedAt());

        // Destinations
        List<Destination> destinations = safeStream(
                travel.getDestinations()
        ).toList();

        document.setDestinationCities(
                destinations.stream()
                        .map(Destination::getCity)
                        .filter(Objects::nonNull)
                        .toList()
        );

        document.setDestinationCountries(
                destinations.stream()
                        .map(Destination::getCountry)
                        .filter(Objects::nonNull)
                        .toList()
        );
        document.setDestinationIds(destinations.stream().map(Destination::getId).filter(Objects::nonNull).toList());

        // Transportations
        var transportations = safeStream(
                travel.getTransportations()
        ).toList();

        document.setTransportTypes(
                transportations.stream()
                        .map(t -> t.getType() != null
                                ? t.getType().name()
                                : null)
                        .filter(Objects::nonNull)
                        .toList()
        );

        document.setTransportOrigins(
                transportations.stream()
                        .map(t -> t.getOrigin())
                        .filter(Objects::nonNull)
                        .toList()
        );

        document.setTransportDestinations(
                transportations.stream()
                        .map(t -> t.getDestination())
                        .filter(Objects::nonNull)
                        .toList()
        );

        // Activities inside destinations
        document.setActivityNames(
                destinations.stream()
                        .flatMap(d -> safeStream(d.getActivities()))
                        .map(a -> a.getName())
                        .filter(Objects::nonNull)
                        .toList()
        );

        document.setActivityDescriptions(
                destinations.stream()
                        .flatMap(d -> safeStream(d.getActivities()))
                        .map(a -> a.getDescription())
                        .filter(Objects::nonNull)
                        .toList()
        );

        // Accommodations inside destinations
        document.setAccommodationNames(
                destinations.stream()
                        .flatMap(d -> safeStream(d.getAccommodations()))
                        .map(a -> a.getName())
                        .filter(Objects::nonNull)
                        .toList()
        );

        document.setAccommodationAddresses(
                destinations.stream()
                        .flatMap(d -> safeStream(d.getAccommodations()))
                        .map(a -> a.getAddress())
                        .filter(Objects::nonNull)
                        .toList()
        );

        return document;
    }

    private <T> Stream<T> safeStream(List<T> list) {
        return list == null
                ? Stream.empty()
                : list.stream().filter(Objects::nonNull);
    }
}
