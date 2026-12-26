package travel_plan.travel.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.times;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

import org.springframework.context.ApplicationEventPublisher;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import travel_plan.travel.dto.request.CreateAccommodationRequest;
import travel_plan.travel.dto.request.CreateActivityRequest;
import travel_plan.travel.dto.request.CreateDestinationRequest;
import travel_plan.travel.dto.request.CreateTransportationRequest;
import travel_plan.travel.dto.request.UpdateAccommodationRequest;
import travel_plan.travel.dto.request.UpdateActivityRequest;
import travel_plan.travel.dto.request.UpdateDestinationRequest;
import travel_plan.travel.dto.request.UpdateTransportationRequest;
import travel_plan.travel.exceptions.ApiException;
import travel_plan.travel.mapper.TravelMapper;
import travel_plan.travel.model.Accommodation;
import travel_plan.travel.model.Activity;
import travel_plan.travel.model.Destination;
import travel_plan.travel.model.Travel;
import travel_plan.travel.model.Transportation;
import travel_plan.travel.model.enums.TransportType;
import travel_plan.travel.repository.AccommodationRepository;
import travel_plan.travel.repository.ActivityRepository;
import travel_plan.travel.repository.DestinationRepository;
import travel_plan.travel.repository.TransportationRepository;
import travel_plan.travel.repository.TravelRepository;

@ExtendWith(MockitoExtension.class)
class TravelItemServicesTest {

    @Mock
    private AccommodationRepository accommodationRepository;
    @Mock
    private ActivityRepository activityRepository;
    @Mock
    private DestinationRepository destinationRepository;
    @Mock
    private TransportationRepository transportationRepository;
    @Mock
    private TravelRepository travelRepository;
    @Mock
    private TravelGraphService travelGraphService;
    @Mock
    private TravelEventOutboxService travelEventOutboxService;
    @Mock
    private ApplicationEventPublisher eventPublisher;
    @Spy
    private TravelMapper travelMapper = new TravelMapper();

    @InjectMocks
    private AccommodationService accommodationService;
    @InjectMocks
    private ActivityService activityService;
    @InjectMocks
    private DestinationService destinationService;
    @InjectMocks
    private TransportationService transportationService;

    private final UUID travelId = UUID.randomUUID();

    @Test
    void addAccommodationTrimsNameAndAssociatesItWithDestination() {
        UUID destinationId = UUID.randomUUID();
        Travel travel = editableTravel();
        Destination destination = destination(destinationId, travel);
        when(destinationRepository.findTravelIdById(destinationId)).thenReturn(Optional.of(travelId));
        when(travelRepository.findByIdForUpdate(travelId)).thenReturn(Optional.of(travel));
        when(accommodationRepository.save(any(Accommodation.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        var response = accommodationService.addAccommodation(destinationId,
                new CreateAccommodationRequest("  Hotel  ", "Address", date(3), date(5), BigDecimal.TEN));

        assertThat(response.name()).isEqualTo("Hotel");
        assertThat(destination.getAccommodations()).singleElement().satisfies(saved -> {
            assertThat(saved.getDestination()).isSameAs(destination);
            assertThat(saved.getCheckIn()).isEqualTo(date(3));
        });
        verify(travelEventOutboxService).enqueueUpsert(travel);
    }

    @Test
    void accommodationRejectsDatesOutsideDestinationAndUpdatesExistingItems() {
        UUID accommodationId = UUID.randomUUID();
        Travel travel = editableTravel();
        Destination destination = destination(UUID.randomUUID(), travel);
        Accommodation accommodation = new Accommodation();
        accommodation.setId(accommodationId);
        destination.addAccommodation(accommodation);
        when(accommodationRepository.findTravelIdById(accommodationId)).thenReturn(Optional.of(travelId));
        when(travelRepository.findByIdForUpdate(travelId)).thenReturn(Optional.of(travel));
        when(accommodationRepository.save(any(Accommodation.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        assertThatThrownBy(() -> accommodationService.updateAccommodation(accommodationId,
                new UpdateAccommodationRequest("Hotel", null, date(1), date(5), BigDecimal.TEN)))
                .isInstanceOf(ApiException.class);

        var response = accommodationService.updateAccommodation(accommodationId,
                new UpdateAccommodationRequest("  New hotel ", "Address", date(3), date(5), BigDecimal.TEN));
        assertThat(response.name()).isEqualTo("New hotel");
        assertThat(accommodation.getAddress()).isEqualTo("Address");
        verify(travelEventOutboxService).enqueueUpsert(travel);
    }

    @Test
    void deleteAccommodationRemovesItsDestinationRelationship() {
        UUID accommodationId = UUID.randomUUID();
        Travel travel = editableTravel();
        Destination destination = destination(UUID.randomUUID(), travel);
        Accommodation accommodation = new Accommodation();
        accommodation.setId(accommodationId);
        destination.addAccommodation(accommodation);
        when(accommodationRepository.findTravelIdById(accommodationId)).thenReturn(Optional.of(travelId));
        when(travelRepository.findByIdForUpdate(travelId)).thenReturn(Optional.of(travel));

        accommodationService.deleteAccommodation(accommodationId);

        assertThat(destination.getAccommodations()).isEmpty();
        assertThat(accommodation.getDestination()).isNull();
        verify(travelEventOutboxService).enqueueUpsert(travel);
    }

    @Test
    void addActivityPersistsTheNewActivity() {
        UUID destinationId = UUID.randomUUID();
        Travel travel = editableTravel();
        Destination destination = destination(destinationId, travel);
        when(destinationRepository.findTravelIdById(destinationId)).thenReturn(Optional.of(travelId));
        when(travelRepository.findByIdForUpdate(travelId)).thenReturn(Optional.of(travel));
        when(activityRepository.save(any(Activity.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        var response = activityService.addActivity(destinationId,
                new CreateActivityRequest("  Museum ", "Visit", date(4), BigDecimal.TEN, true));

        assertThat(response.name()).isEqualTo("Museum");
        assertThat(destination.getActivities()).singleElement().satisfies(activity ->
                assertThat(activity.getDestination()).isSameAs(destination));
        verify(travelEventOutboxService).enqueueUpsert(travel);
    }

    @Test
    void activityDateMustFitDestinationAndUpdateChangesActivity() {
        UUID activityId = UUID.randomUUID();
        Travel travel = editableTravel();
        Destination destination = destination(UUID.randomUUID(), travel);
        Activity activity = new Activity();
        activity.setId(activityId);
        destination.addActivity(activity);
        when(activityRepository.findTravelIdById(activityId)).thenReturn(Optional.of(travelId));
        when(travelRepository.findByIdForUpdate(travelId)).thenReturn(Optional.of(travel));
        when(activityRepository.save(any(Activity.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        assertThatThrownBy(() -> activityService.updateActivity(activityId,
                new UpdateActivityRequest("Tour", null, date(1), BigDecimal.ONE, false)))
                .isInstanceOf(ApiException.class);

        var response = activityService.updateActivity(activityId,
                new UpdateActivityRequest("  Tour ", "Guided", date(4), BigDecimal.ONE, false));
        assertThat(response.name()).isEqualTo("Tour");
        assertThat(activity.getDescription()).isEqualTo("Guided");
        verify(travelEventOutboxService).enqueueUpsert(travel);
    }

    @Test
    void deleteActivityRemovesItsDestinationRelationship() {
        UUID activityId = UUID.randomUUID();
        Travel travel = editableTravel();
        Destination destination = destination(UUID.randomUUID(), travel);
        Activity activity = new Activity();
        activity.setId(activityId);
        destination.addActivity(activity);
        when(activityRepository.findTravelIdById(activityId)).thenReturn(Optional.of(travelId));
        when(travelRepository.findByIdForUpdate(travelId)).thenReturn(Optional.of(travel));

        activityService.deleteActivity(activityId);

        assertThat(destination.getActivities()).isEmpty();
        assertThat(activity.getDestination()).isNull();
        verify(travelEventOutboxService).enqueueUpsert(travel);
    }

    @Test
    void addDestinationChoosesNextPositionAndRejectsDuplicatePosition() {
        Travel travel = editableTravel();
        Destination first = destination(UUID.randomUUID(), travel);
        first.setPosition(0);
        when(travelRepository.findByIdForUpdate(travelId)).thenReturn(Optional.of(travel));
        when(destinationRepository.save(any(Destination.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        var response = destinationService.addDestination(travelId,
                new CreateDestinationRequest("  Rabat ", " Morocco ", date(7), date(8), null));

        assertThat(response.position()).isEqualTo(1);
        assertThat(response.city()).isEqualTo("Rabat");
        verify(destinationRepository).save(any(Destination.class));
        verify(travelGraphService).syncTravel(travel);
        verify(travelEventOutboxService).enqueueUpsert(travel);
        assertThatThrownBy(() -> destinationService.addDestination(travelId,
                new CreateDestinationRequest("Fez", "Morocco", date(4), date(5), 1)))
                .isInstanceOf(ApiException.class);
    }

    @Test
    void updateDestinationRejectsOverlappingDatesAndDeleteDetachesDestination() {
        UUID destinationId = UUID.randomUUID();
        Travel travel = editableTravel();
        Destination destination = destination(destinationId, travel);
        destination.setPosition(0);
        when(destinationRepository.findTravelIdById(destinationId)).thenReturn(Optional.of(travelId));
        when(travelRepository.findByIdForUpdate(travelId)).thenReturn(Optional.of(travel));

        assertThatThrownBy(() -> destinationService.updateDestination(destinationId,
                new UpdateDestinationRequest("Rabat", "Morocco", date(1), date(8), 0)))
                .isInstanceOf(ApiException.class);

        var response = destinationService.updateDestination(destinationId,
                new UpdateDestinationRequest("  Rabat ", " Morocco ", date(3), date(6), 0));
        assertThat(response.city()).isEqualTo("Rabat");
        assertThat(destination.getCountry()).isEqualTo("Morocco");

        destinationService.deleteDestination(destinationId);
        assertThat(travel.getDestinations()).isEmpty();
        assertThat(destination.getTravel()).isNull();
        verify(travelGraphService, times(2)).syncTravel(travel);
        verify(travelEventOutboxService, times(2)).enqueueUpsert(travel);
    }

    @Test
    void addTransportationValidatesTravelDatesAndAssociatesItWithTravel() {
        Travel travel = editableTravel();
        when(travelRepository.findByIdForUpdate(travelId)).thenReturn(Optional.of(travel));
        when(transportationRepository.save(any(Transportation.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        var response = transportationService.addTransportation(travelId,
                new CreateTransportationRequest(TransportType.FLIGHT, "  RAK ", "CMN",
                        time(2), time(4), BigDecimal.TEN));

        assertThat(response.origin()).isEqualTo("RAK");
        assertThat(travel.getTransportations()).singleElement().satisfies(transportation ->
                assertThat(transportation.getTravel()).isSameAs(travel));
        verify(transportationRepository).save(any(Transportation.class));
        verify(travelEventOutboxService).enqueueUpsert(travel);

        assertThatThrownBy(() -> transportationService.addTransportation(travelId,
                new CreateTransportationRequest(TransportType.FLIGHT, "RAK", "CMN",
                        time(1), time(4), BigDecimal.TEN)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void updateAndDeleteTransportationUseTravelRelationship() {
        UUID transportationId = UUID.randomUUID();
        Travel travel = editableTravel();
        Transportation transportation = new Transportation();
        transportation.setId(transportationId);
        travel.addTransportation(transportation);
        when(transportationRepository.findTravelIdById(transportationId)).thenReturn(Optional.of(travelId));
        when(travelRepository.findByIdForUpdate(travelId)).thenReturn(Optional.of(travel));

        var response = transportationService.updateTransportation(transportationId,
                new UpdateTransportationRequest(TransportType.BUS, "  RAK ", " FEZ ",
                        time(3), time(5), BigDecimal.ONE));

        assertThat(response.type()).isEqualTo(TransportType.BUS);
        assertThat(transportation.getDestination()).isEqualTo("FEZ");
        transportationService.deleteTransportation(transportationId);
        assertThat(travel.getTransportations()).isEmpty();
        assertThat(transportation.getTravel()).isNull();
        verify(travelEventOutboxService, times(2)).enqueueUpsert(travel);
    }

    private Travel editableTravel() {
        Travel travel = new Travel();
        travel.setId(travelId);
        travel.setStartDate(date(2));
        travel.setEndDate(date(8));
        return travel;
    }

    private Destination destination(UUID id, Travel travel) {
        Destination destination = new Destination();
        destination.setId(id);
        destination.setArrivalDate(date(3));
        destination.setDepartureDate(date(7));
        travel.addDestination(destination);
        return destination;
    }

    private LocalDate date(int day) {
        return LocalDate.of(2026, 1, day);
    }

    private LocalDateTime time(int day) {
        return date(day).atTime(12, 0);
    }
}
