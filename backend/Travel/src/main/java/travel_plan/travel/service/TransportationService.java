package travel_plan.travel.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;

import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import travel_plan.travel.repository.TravelRepository;
import travel_plan.travel.dto.request.CreateTransportationRequest;
import travel_plan.travel.dto.request.UpdateTransportationRequest;
import travel_plan.travel.dto.response.TransportationResponse;
import travel_plan.travel.exceptions.ApiException;
import travel_plan.travel.mapper.TravelMapper;
import travel_plan.travel.model.Transportation;
import travel_plan.travel.model.Travel;
import travel_plan.travel.model.enums.TransportType;
import travel_plan.travel.repository.TransportationRepository;
import travel_plan.travel.search.event.TravelIndexingEvent;
import travel_plan.travel.security.TravelOwnerAuthorization;

@Service
@RequiredArgsConstructor
public class TransportationService {
    private static final int MAX_TRANSPORTATIONS = 30;
    private final TransportationRepository transportationRepository;
    private final TravelRepository travelRepository;
    private final TravelMapper travelMapper;
    private final ApplicationEventPublisher eventPublisher;

    @Transactional
    public TransportationResponse addTransportation(UUID travelId, CreateTransportationRequest req) {
        Travel travel = travelRepository.findByIdForUpdate(travelId)
                .orElseThrow(() -> ApiException.notFound("Travel not found"));
        TravelOwnerAuthorization.assertCanManage(travel);
        travel.assertEditable();

        if (travel.getTransportations().size() >= MAX_TRANSPORTATIONS) {
            throw new IllegalArgumentException("A travel cannot have more than "
                    + MAX_TRANSPORTATIONS + " transportations");
        }
        validateTimes(travel, req.departureTime(), req.arrivalTime());

        Transportation t = new Transportation();
        apply(t, req.type(), req.origin(), req.destination(),
                req.departureTime(), req.arrivalTime(), req.price());
        travel.addTransportation(t);
        Transportation savedTransportation = transportationRepository.save(t);
        eventPublisher.publishEvent(new TravelIndexingEvent(travel.getId()));
        return travelMapper.toTransportation(savedTransportation);
    }

    private void validateTimes(Travel travel, LocalDateTime departure, LocalDateTime arrival) {
        checkInsideTravel(travel, departure, "Departure");
        checkInsideTravel(travel, arrival, "Arrival");
    }

    private void checkInsideTravel(Travel travel, LocalDateTime time, String label) {
        if (time == null)
            return;
        LocalDate date = time.toLocalDate();
        if (date.isBefore(travel.getStartDate()) || date.isAfter(travel.getEndDate())) {
            throw new IllegalArgumentException(label + " must be within the travel dates");
        }
    }

    private void apply(Transportation t, TransportType type, String origin, String destination,
            LocalDateTime departure, LocalDateTime arrival, BigDecimal price) {
        t.setType(type);
        t.setOrigin(origin.trim());
        t.setDestination(destination.trim());
        t.setDepartureTime(departure);
        t.setArrivalTime(arrival);
        t.setPrice(price);
    }

    @Transactional
    public TransportationResponse updateTransportation(UUID id, UpdateTransportationRequest req) {
        Travel travel = lockTravelOfTransportation(id);
        TravelOwnerAuthorization.assertCanManage(travel);
        travel.assertEditable();

        Transportation t = findTransportation(travel, id);
        validateTimes(travel, req.departureTime(), req.arrivalTime());
        apply(t, req.type(), req.origin(), req.destination(),
                req.departureTime(), req.arrivalTime(), req.price());
        eventPublisher.publishEvent(new TravelIndexingEvent(travel.getId()));
        return travelMapper.toTransportation(t);
    }

    private Travel lockTravelOfTransportation(UUID transportationId) {
        UUID travelId = transportationRepository.findTravelIdById(transportationId)
                .orElseThrow(() -> ApiException.notFound("Transportation not found"));
        return travelRepository.findByIdForUpdate(travelId)
                .orElseThrow(() -> ApiException.notFound("Travel not found"));
    }

    private Transportation findTransportation(Travel travel, UUID id) {
        return travel.getTransportations().stream()
                .filter(x -> x.getId().equals(id))
                .findFirst()
                .orElseThrow(() -> ApiException.notFound("Transportation not found"));
    }

    @Transactional
    public void deleteTransportation(UUID id) {
        Travel travel = lockTravelOfTransportation(id);
        TravelOwnerAuthorization.assertCanManage(travel);
        travel.assertEditable();
        travel.removeTransportation(findTransportation(travel, id));
        eventPublisher.publishEvent(new TravelIndexingEvent(travel.getId()));
    }
}
