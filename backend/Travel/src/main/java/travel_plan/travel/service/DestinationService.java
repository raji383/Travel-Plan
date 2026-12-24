package travel_plan.travel.service;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;

import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import travel_plan.travel.dto.request.CreateDestinationRequest;
import travel_plan.travel.dto.request.UpdateDestinationRequest;
import travel_plan.travel.dto.response.DestinationResponse;
import travel_plan.travel.exceptions.ApiException;
import travel_plan.travel.mapper.TravelMapper;
import travel_plan.travel.model.Activity;
import travel_plan.travel.model.Destination;
import travel_plan.travel.model.Travel;
import travel_plan.travel.repository.DestinationRepository;
import travel_plan.travel.repository.TravelRepository;
import travel_plan.travel.search.event.TravelIndexingEvent;
import travel_plan.travel.security.TravelOwnerAuthorization;

@Service
@RequiredArgsConstructor
public class DestinationService {
    private final TravelRepository travelRepository;
    private final TravelMapper travelMapper;
    private final DestinationRepository destinationRepository;
    private final TravelGraphService travelGraphService;
    private final ApplicationEventPublisher eventPublisher;

    private static final int MAX_DESTINATIONS = 10;

    @Transactional
    public DestinationResponse addDestination(UUID travelId, CreateDestinationRequest req) {
        Travel travel = travelRepository.findByIdForUpdate(travelId)
                .orElseThrow(() -> ApiException.badRequest("Travel not found"));
        TravelOwnerAuthorization.assertCanManage(travel);
        travel.assertEditable();

        List<Destination> existing = travel.getDestinations();
        if (existing.size() >= MAX_DESTINATIONS) {
            throw ApiException.badRequest("Too many destinations");
        }

        int position = req.position() != null ? req.position()
                : existing.stream().mapToInt(Destination::getPosition).max().orElse(-1) + 1;
        if (existing.stream().anyMatch(d -> d.getPosition() == position)) {
            throw ApiException.badRequest("Position " + position + " is already used");
        }

        validateDates(travel, existing, null, position, req.arrivalDate(), req.departureDate());

        Destination d = new Destination();
        d.setCity(req.city().trim());
        d.setCountry(req.country().trim());
        d.setArrivalDate(req.arrivalDate());
        d.setDepartureDate(req.departureDate());
        d.setPosition(position);
        travel.addDestination(d);
        Destination savedDestination = destinationRepository.save(d);
        travelGraphService.syncTravel(travel);
        eventPublisher.publishEvent(new TravelIndexingEvent(travel.getId()));

        return travelMapper.toDestination(savedDestination);
    }

    private void validateDates(Travel travel, List<Destination> all, UUID selfId,
            int position, LocalDate arrival, LocalDate departure) {
        if (arrival != null && arrival.isBefore(travel.getStartDate())
                || departure != null && departure.isAfter(travel.getEndDate())
                || arrival != null && arrival.isAfter(travel.getEndDate())
                || departure != null && departure.isBefore(travel.getStartDate())) {
            throw ApiException.badRequest("Destination dates must be within the travel dates");
        }

        List<Destination> others = all.stream()
                .filter(x -> !x.getId().equals(selfId)).toList();

        others.stream().filter(x -> x.getPosition() < position)
                .max(Comparator.comparingInt(Destination::getPosition))
                .ifPresent(prev -> {
                    if (arrival != null && prev.getDepartureDate() != null
                            && arrival.isBefore(prev.getDepartureDate())) {
                        throw ApiException.badRequest("Arrival is before the previous destination's departure");
                    }
                });

        others.stream().filter(x -> x.getPosition() > position)
                .min(Comparator.comparingInt(Destination::getPosition))
                .ifPresent(next -> {
                    if (departure != null && next.getArrivalDate() != null
                            && departure.isAfter(next.getArrivalDate())) {
                        throw ApiException.badRequest("Departure is after the next destination's arrival");
                    }
                });
    }

    private void ensureActivitiesFit(Destination d, LocalDate arrival, LocalDate departure) {
        for (Activity a : d.getActivities()) {
            LocalDate date = a.getActivityDate();
            if (date == null)
                continue;
            if (arrival != null && date.isBefore(arrival)
                    || departure != null && date.isAfter(departure)) {
                throw new IllegalArgumentException(
                        "Activity '" + a.getName() + "' falls outside the new destination dates");
            }
        }
    }

    @Transactional
    public DestinationResponse updateDestination(UUID id, UpdateDestinationRequest req) {
        Travel travel = lockTravelOf(id);
        TravelOwnerAuthorization.assertCanManage(travel);
        travel.assertEditable();

        Destination d = findIn(travel, id);

        int position = req.position() != null ? req.position() : d.getPosition();
        boolean taken = travel.getDestinations().stream()
                .anyMatch(x -> !x.getId().equals(id) && x.getPosition() == position);
        if (taken) {
            throw ApiException.conflict("Position " + position + " is already used");
        }

        validateDates(travel, travel.getDestinations(), id, position,
                req.arrivalDate(), req.departureDate());
        ensureActivitiesFit(d, req.arrivalDate(), req.departureDate());
        d.setCity(req.city().trim());
        d.setCountry(req.country().trim());
        d.setArrivalDate(req.arrivalDate());
        d.setDepartureDate(req.departureDate());
        d.setPosition(position);
        travelGraphService.syncTravel(travel);
        eventPublisher.publishEvent(new TravelIndexingEvent(travel.getId()));

        return travelMapper.toDestination(d);
    }

    @Transactional
    public void deleteDestination(UUID id) {
        Travel travel = lockTravelOf(id);
        TravelOwnerAuthorization.assertCanManage(travel);
        travel.assertEditable();
        travel.removeDestination(findIn(travel, id));
        travelGraphService.syncTravel(travel);
        eventPublisher.publishEvent(new TravelIndexingEvent(travel.getId()));
    }

    private Travel lockTravelOf(UUID destinationId) {
        UUID travelId = destinationRepository.findTravelIdById(destinationId)
                .orElseThrow(() -> ApiException.notFound("Destination not found"));
        return travelRepository.findByIdForUpdate(travelId)
                .orElseThrow(() -> ApiException.notFound("Travel not found"));
    }

    private Destination findIn(Travel travel, UUID destinationId) {
        return travel.getDestinations().stream()
                .filter(x -> x.getId().equals(destinationId))
                .findFirst()
                .orElseThrow(() -> ApiException.notFound("Destination not found"));
    }
}
