package travel_plan.travel.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;

import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import travel_plan.travel.dto.request.CreateActivityRequest;
import travel_plan.travel.dto.request.UpdateActivityRequest;
import travel_plan.travel.dto.response.ActivityResponse;
import travel_plan.travel.exceptions.ApiException;
import travel_plan.travel.mapper.TravelMapper;
import travel_plan.travel.model.Activity;
import travel_plan.travel.model.Destination;
import travel_plan.travel.model.Travel;
import travel_plan.travel.repository.ActivityRepository;
import travel_plan.travel.repository.DestinationRepository;
import travel_plan.travel.repository.TravelRepository;
import travel_plan.travel.search.event.TravelIndexingEvent;
import travel_plan.travel.security.TravelOwnerAuthorization;

@Service
@RequiredArgsConstructor
public class ActivityService {
    private static final int MAX_ACTIVITIES_PER_DESTINATION = 20;
    private final ActivityRepository activityRepository;
    private final TravelRepository travelRepository;
    private final DestinationRepository destinationRepository;
    private final TravelMapper travelMapper;
    private final ApplicationEventPublisher eventPublisher;

    @Transactional
    public ActivityResponse addActivity(UUID destinationId, CreateActivityRequest req) {
        UUID travelId = destinationRepository.findTravelIdById(destinationId)
                .orElseThrow(() -> ApiException.notFound("Destination not found"));
        Travel travel = travelRepository.findByIdForUpdate(travelId)
                .orElseThrow(() -> ApiException.notFound("Travel not found"));
        TravelOwnerAuthorization.assertCanManage(travel);
        travel.assertEditable();

        Destination destination = findDestination(travel, destinationId);

        if (destination.getActivities().size() >= MAX_ACTIVITIES_PER_DESTINATION) {
            throw ApiException.badRequest("A destination cannot have more than "
                    + MAX_ACTIVITIES_PER_DESTINATION + " activities");
        }
        validateActivityDate(travel, destination, req.activityDate());

        Activity a = new Activity();
        applyActivity(a, req.name(), req.description(), req.activityDate(), req.price(), req.optional());
        destination.addActivity(a);
        Activity savedActivity = activityRepository.save(a);
        eventPublisher.publishEvent(new TravelIndexingEvent(travel.getId()));
        return travelMapper.toActivity(savedActivity);
    }

    @Transactional
    public ActivityResponse updateActivity(UUID id, UpdateActivityRequest req) {
        Travel travel = lockTravelOfActivity(id);
        TravelOwnerAuthorization.assertCanManage(travel);
        travel.assertEditable();

        Activity a = findActivity(travel, id);
        validateActivityDate(travel, a.getDestination(), req.activityDate());
        applyActivity(a, req.name(), req.description(), req.activityDate(), req.price(), req.optional());
        Activity updatedActivity = activityRepository.save(a);
        eventPublisher.publishEvent(new TravelIndexingEvent(travel.getId()));
        return travelMapper.toActivity(updatedActivity);
    }

    @Transactional
    public void deleteActivity(UUID id) {
        Travel travel = lockTravelOfActivity(id);
        TravelOwnerAuthorization.assertCanManage(travel);
        travel.assertEditable();

        Activity a = findActivity(travel, id);
        a.getDestination().removeActivity(a);
        eventPublisher.publishEvent(new TravelIndexingEvent(travel.getId()));
    }

    private Destination findDestination(Travel travel, UUID destinationId) {
        return travel.getDestinations().stream()
                .filter(d -> d.getId().equals(destinationId))
                .findFirst()
                .orElseThrow(() -> ApiException.notFound("Destination not found"));
    }

    private void validateActivityDate(Travel travel, Destination destination, LocalDate date) {
        if (date == null)
            return;

        if (date.isBefore(travel.getStartDate()) || date.isAfter(travel.getEndDate())) {
            throw ApiException.badRequest("Activity date must be within the travel dates");
        }
        if (destination.getArrivalDate() != null && date.isBefore(destination.getArrivalDate())) {
            throw ApiException.badRequest("Activity date is before the destination's arrival date");
        }
        if (destination.getDepartureDate() != null && date.isAfter(destination.getDepartureDate())) {
            throw ApiException.badRequest("Activity date is after the destination's departure date");
        }
    }

    private void applyActivity(Activity a, String name, String description,
            LocalDate date, BigDecimal price, boolean optional) {
        a.setName(name.trim());
        a.setDescription(description);
        a.setActivityDate(date);
        a.setPrice(price);
        a.setOptional(optional);
    }

    private Activity findActivity(Travel travel, UUID activityId) {
        return travel.getDestinations().stream()
                .flatMap(d -> d.getActivities().stream())
                .filter(a -> a.getId().equals(activityId))
                .findFirst()
                .orElseThrow(() -> ApiException.notFound("Activity not found"));
    }

    private Travel lockTravelOfActivity(UUID activityId) {
        UUID travelId = activityRepository.findTravelIdById(activityId)
                .orElseThrow(() -> ApiException.notFound("Activity not found"));
        return travelRepository.findByIdForUpdate(travelId)
                .orElseThrow(() -> ApiException.notFound("Travel not found"));
    }

}
