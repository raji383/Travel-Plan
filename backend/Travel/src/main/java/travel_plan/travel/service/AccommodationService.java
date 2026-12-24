package travel_plan.travel.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;

import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import travel_plan.travel.dto.request.CreateAccommodationRequest;
import travel_plan.travel.dto.request.UpdateAccommodationRequest;
import travel_plan.travel.dto.response.AccommodationResponse;
import travel_plan.travel.exceptions.ApiException;
import travel_plan.travel.mapper.TravelMapper;
import travel_plan.travel.model.Accommodation;
import travel_plan.travel.model.Destination;
import travel_plan.travel.model.Travel;
import travel_plan.travel.repository.AccommodationRepository;
import travel_plan.travel.repository.DestinationRepository;
import travel_plan.travel.repository.TravelRepository;
import travel_plan.travel.search.event.TravelIndexingEvent;
import travel_plan.travel.security.TravelOwnerAuthorization;

@Service
@RequiredArgsConstructor
public class AccommodationService {
    private static final int MAX_ACCOMMODATIONS_PER_DESTINATION = 5;
    private final AccommodationRepository accommodationRepository;
    private final TravelRepository travelRepository;
    private final DestinationRepository destinationRepository;
    private final TravelMapper travelMapper;
    private final ApplicationEventPublisher eventPublisher;

    @Transactional
    public AccommodationResponse addAccommodation(UUID destinationId, CreateAccommodationRequest req) {
        UUID travelId = destinationRepository.findTravelIdById(destinationId)
                .orElseThrow(() -> ApiException.notFound("Destination not found"));
        Travel travel = travelRepository.findByIdForUpdate(travelId)
                .orElseThrow(() -> ApiException.notFound("Travel not found"));
        TravelOwnerAuthorization.assertCanManage(travel);
        travel.assertEditable();

        Destination destination = findDestination(travel, destinationId);

        if (destination.getAccommodations().size() >= MAX_ACCOMMODATIONS_PER_DESTINATION) {
            throw ApiException.badRequest("A destination cannot have more than "
                    + MAX_ACCOMMODATIONS_PER_DESTINATION + " accommodations");
        }
        validateAccommodationDates(travel, destination, req.checkIn(), req.checkOut());

        Accommodation a = new Accommodation();
        applyAccommodation(a, req.name(), req.address(), req.checkIn(), req.checkOut(), req.price());
        destination.addAccommodation(a);
        Accommodation savedAccommodation = accommodationRepository.save(a);
        eventPublisher.publishEvent(new TravelIndexingEvent(travel.getId()));
        return travelMapper.toAccommodation(savedAccommodation);
    }

    @Transactional
    public AccommodationResponse updateAccommodation(UUID id, UpdateAccommodationRequest req) {
        Travel travel = lockTravelOfAccommodation(id);
        TravelOwnerAuthorization.assertCanManage(travel);
        travel.assertEditable();

        Accommodation a = findAccommodation(travel, id);
        validateAccommodationDates(travel, a.getDestination(), req.checkIn(), req.checkOut());
        applyAccommodation(a, req.name(), req.address(), req.checkIn(), req.checkOut(), req.price());
        Accommodation updatedAccommodation = accommodationRepository.save(a);
        eventPublisher.publishEvent(new TravelIndexingEvent(travel.getId()));
        return travelMapper.toAccommodation(updatedAccommodation);
    }

    @Transactional
    public void deleteAccommodation(UUID id) {
        Travel travel = lockTravelOfAccommodation(id);
        TravelOwnerAuthorization.assertCanManage(travel);
        travel.assertEditable();

        Accommodation a = findAccommodation(travel, id);
        a.getDestination().removeAccommodation(a);
        eventPublisher.publishEvent(new TravelIndexingEvent(travel.getId()));
    }

    private Destination findDestination(Travel travel, UUID destinationId) {
        return travel.getDestinations().stream()
                .filter(d -> d.getId().equals(destinationId))
                .findFirst()
                .orElseThrow(() -> ApiException.notFound("Destination not found"));
    }

    private void validateAccommodationDates(Travel travel, Destination destination, LocalDate checkIn,
            LocalDate checkOut) {
        if (checkIn == null || checkOut == null)
            return;

        if (checkIn.isAfter(checkOut)) {
            throw ApiException.badRequest("Check-in date must be before or equal to check-out date");
        }

        if (checkIn.isBefore(travel.getStartDate()) || checkOut.isAfter(travel.getEndDate())) {
            throw ApiException.badRequest("Accommodation dates must be within the travel dates");
        }
        if (destination.getArrivalDate() != null && checkIn.isBefore(destination.getArrivalDate())) {
            throw ApiException.badRequest("Check-in date is before the destination's arrival date");
        }
        if (destination.getDepartureDate() != null && checkOut.isAfter(destination.getDepartureDate())) {
            throw ApiException.badRequest("Check-out date is after the destination's departure date");
        }
    }

    private void applyAccommodation(Accommodation a, String name, String address, LocalDate checkIn, LocalDate checkOut,
            BigDecimal price) {
        a.setName(name.trim());
        a.setAddress(address);
        a.setCheckIn(checkIn);
        a.setCheckOut(checkOut);
        a.setPrice(price);
    }

    private Travel lockTravelOfAccommodation(UUID accommodationId) {
        UUID travelId = accommodationRepository.findTravelIdById(accommodationId)
                .orElseThrow(() -> ApiException.notFound("Accommodation not found"));
        return travelRepository.findByIdForUpdate(travelId)
                .orElseThrow(() -> ApiException.notFound("Travel not found"));
    }

    private Accommodation findAccommodation(Travel travel, UUID accommodationId) {
        return travel.getDestinations().stream()
                .flatMap(d -> d.getAccommodations().stream())
                .filter(a -> a.getId().equals(accommodationId))
                .findFirst()
                .orElseThrow(() -> ApiException.notFound("Accommodation not found"));
    }
}
