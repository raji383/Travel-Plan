package travel_plan.travel.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.security.Principal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.multipart.MultipartFile;

import travel_plan.travel.dto.request.ChangeTravelStatusRequest;
import travel_plan.travel.dto.request.CreateAccommodationRequest;
import travel_plan.travel.dto.request.CreateActivityRequest;
import travel_plan.travel.dto.request.CreateDestinationRequest;
import travel_plan.travel.dto.request.CreateTransportationRequest;
import travel_plan.travel.dto.request.CreateTravelRequest;
import travel_plan.travel.dto.request.UpdateAccommodationRequest;
import travel_plan.travel.dto.request.UpdateActivityRequest;
import travel_plan.travel.dto.request.UpdateDestinationRequest;
import travel_plan.travel.dto.request.UpdateDiscountRequest;
import travel_plan.travel.dto.request.UpdateTransportationRequest;
import travel_plan.travel.dto.request.UpdateTravelRequest;
import travel_plan.travel.dto.response.PopularDestinationResponse;
import travel_plan.travel.dto.response.TravelResponse;
import travel_plan.travel.model.enums.TransportType;
import travel_plan.travel.model.enums.TravelStatus;
import travel_plan.travel.service.AccommodationService;
import travel_plan.travel.service.ActivityService;
import travel_plan.travel.service.DestinationService;
import travel_plan.travel.service.MediaService;
import travel_plan.travel.service.TransportationService;
import travel_plan.travel.service.TravelService;

@ExtendWith(MockitoExtension.class)
class ControllerDelegationTest {

    @Mock
    private TravelService travelService;
    @Mock
    private AccommodationService accommodationService;
    @Mock
    private ActivityService activityService;
    @Mock
    private DestinationService destinationService;
    @Mock
    private TransportationService transportationService;
    @Mock
    private MediaService mediaService;

    @InjectMocks
    private TravelController travelController;
    @InjectMocks
    private AccommodationController accommodationController;
    @InjectMocks
    private ActivityController activityController;
    @InjectMocks
    private DestinationController destinationController;
    @InjectMocks
    private TransportationController transportationController;
    @InjectMocks
    private MediaController mediaController;

    private final Principal principal = () -> "admin";

    @Test
    void travelControllerReturnsExpectedStatusesAndPassesAuthenticatedUser() {
        UUID travelId = UUID.randomUUID();
        TravelResponse created = new TravelResponse(
                travelId, "Trip", null, date(1), date(2), 2, BigDecimal.TEN,
                BigDecimal.ZERO, BigDecimal.TEN, "MAD", TravelStatus.DRAFT, null, null);
        when(travelService.create(any(CreateTravelRequest.class), eq("admin"))).thenReturn(created);
        List<PopularDestinationResponse> popularDestinations = List.of(
                new PopularDestinationResponse("Rabat", 3));
        when(travelService.getPopularDestinations()).thenReturn(popularDestinations);
        when(travelService.getTravelIdsByManager("manager-1")).thenReturn(List.of(travelId));

        assertThat(travelController.getTravels(null, null, null, null, null,
                null, null, "date", 0, 10).getStatusCode())
                .isEqualTo(HttpStatus.OK);
        assertThat(travelController.getTravelById(travelId).getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(travelController.getPopularDestinations().getBody()).isEqualTo(popularDestinations);
        assertThat(travelController.getManagerTravelIds("manager-1").getBody())
                .containsExactly(travelId);
        var createResponse = travelController.create(
                new CreateTravelRequest("Trip", null, date(1), date(2), BigDecimal.TEN, null), principal);
        assertThat(createResponse.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(createResponse.getHeaders().getLocation()).hasToString("/api/travels/" + travelId);

        travelController.putMethodName(
                new UpdateTravelRequest("Trip", null, date(1), date(2), BigDecimal.TEN),
                principal, travelId.toString());
        travelController.postMethodName(principal, travelId.toString());
        travelController.discountTravel(principal, travelId.toString(), new UpdateDiscountRequest(BigDecimal.TEN));
        travelController.changeStatus(principal, travelId, new ChangeTravelStatusRequest(TravelStatus.PUBLISHED));
        travelController.deleteTravel(travelId);

        verify(travelService).update(travelId.toString(),
                new UpdateTravelRequest("Trip", null, date(1), date(2), BigDecimal.TEN), "admin");
        verify(travelService).changeStatus(travelId, "admin", TravelStatus.PUBLISHED);
        verify(travelService).deleteTravel(travelId);
        verify(travelService).getPopularDestinations();
        verify(travelService).getTravelIdsByManager("manager-1");
    }

    @Test
    void accommodationAndActivityControllersDelegateCreateUpdateAndDelete() {
        UUID id = UUID.randomUUID();
        var accommodation = new CreateAccommodationRequest("Hotel", null, null, null, BigDecimal.ONE);
        var updateAccommodation = new UpdateAccommodationRequest("Hotel", null, null, null, BigDecimal.ONE);
        assertThat(accommodationController.create(id, accommodation).getStatusCode())
                .isEqualTo(HttpStatus.CREATED);
        assertThat(accommodationController.update(id, updateAccommodation).getStatusCode())
                .isEqualTo(HttpStatus.OK);
        assertThat(accommodationController.delete(id).getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);

        var activity = new CreateActivityRequest("Tour", null, null, BigDecimal.ONE, false);
        var updateActivity = new UpdateActivityRequest("Tour", null, null, BigDecimal.ONE, false);
        assertThat(activityController.create(id, activity).getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(activityController.update(id, updateActivity).getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(activityController.delete(id).getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);

        verify(accommodationService).addAccommodation(id, accommodation);
        verify(accommodationService).updateAccommodation(id, updateAccommodation);
        verify(accommodationService).deleteAccommodation(id);
        verify(activityService).addActivity(id, activity);
        verify(activityService).updateActivity(id, updateActivity);
        verify(activityService).deleteActivity(id);
    }

    @Test
    void destinationAndTransportationControllersDelegateCreateUpdateAndDelete() {
        UUID id = UUID.randomUUID();
        var destination = new CreateDestinationRequest("Rabat", "Morocco", null, null, null);
        var updateDestination = new UpdateDestinationRequest("Rabat", "Morocco", null, null, null);
        assertThat(destinationController.postMethodName(destination, id).getStatusCode())
                .isEqualTo(HttpStatus.CREATED);
        assertThat(destinationController.update(id, updateDestination).getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(destinationController.delete(id).getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);

        var transportation = new CreateTransportationRequest(
                TransportType.FLIGHT, "Rabat", "Fez", null, null, BigDecimal.ONE);
        var updateTransportation = new UpdateTransportationRequest(
                TransportType.FLIGHT, "Rabat", "Fez", null, null, BigDecimal.ONE);
        assertThat(transportationController.create(id, transportation).getStatusCode())
                .isEqualTo(HttpStatus.CREATED);
        assertThat(transportationController.update(id, updateTransportation).getStatusCode())
                .isEqualTo(HttpStatus.OK);
        assertThat(transportationController.delete(id).getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);

        verify(destinationService).addDestination(id, destination);
        verify(destinationService).updateDestination(id, updateDestination);
        verify(destinationService).deleteDestination(id);
        verify(transportationService).addTransportation(id, transportation);
        verify(transportationService).updateTransportation(id, updateTransportation);
        verify(transportationService).deleteTransportation(id);
    }

    @Test
    void mediaControllerDelegatesEachMediaOperation() {
        UUID mediaId = UUID.randomUUID();
        UUID travelId = UUID.randomUUID();
        var file = new MockMultipartFile("media", "image.png", "image/png", new byte[] { 1 });
        List<MultipartFile> files = List.of(file);

        assertThat(mediaController.create(files, travelId).getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(mediaController.getImage(mediaId).getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(mediaController.getImages(travelId).getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(mediaController.deleteMedia("public-id").getStatusCode()).isEqualTo(HttpStatus.OK);

        verify(mediaService).create(files, travelId);
        verify(mediaService).getImage(mediaId);
        verify(mediaService).getImages(travelId);
        verify(mediaService).deleteImageByPublicId("public-id");
    }

    private LocalDate date(int day) {
        return LocalDate.of(2026, 1, day);
    }
}
