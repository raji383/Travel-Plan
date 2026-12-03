package travel_plan.travel.mapper;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Component;

import travel_plan.travel.dto.request.CreateTravelRequest;
import travel_plan.travel.dto.request.UpdateTravelRequest;
import travel_plan.travel.dto.response.AccommodationResponse;
import travel_plan.travel.dto.response.ActivityResponse;
import travel_plan.travel.dto.response.DestinationResponse;
import travel_plan.travel.dto.response.MediaResponse;
import travel_plan.travel.dto.response.TransportationResponse;
import travel_plan.travel.dto.response.TravelDetailResponse;
import travel_plan.travel.dto.response.TravelResponse;
import travel_plan.travel.model.Accommodation;
import travel_plan.travel.model.Activity;
import travel_plan.travel.model.Destination;
import travel_plan.travel.model.Transportation;
import travel_plan.travel.model.Travel;

@Component
public class TravelMapper {

    public Travel toEntity(CreateTravelRequest r) {
        Travel t = new Travel();
        t.setTitle(r.title().trim());
        t.setDescription(r.description());
        t.setStartDate(r.startDate());
        t.setEndDate(r.endDate());
        t.setBasePrice(r.basePrice());
        t.setDiscountPercent(r.discountPercent() != null ? r.discountPercent() : BigDecimal.ZERO);
        return t;
    }

    public TravelResponse toResponse(Travel t) {
        return new TravelResponse(
                t.getId(), t.getTitle(), t.getDescription(),
                t.getStartDate(), t.getEndDate(), t.getDurationInDays(),
                t.getBasePrice(), t.getDiscountPercent(), t.getFinalPrice(),
                t.getCurrency(), t.getStatus(), t.getCreatedAt(), t.getUpdatedAt());
    }

    public void updateEntity(Travel travel, UpdateTravelRequest request) {
        if (request.title() != null) {
            travel.setTitle(request.title().trim());
        }
        if (request.description() != null) {
            travel.setDescription(request.description());
        }
        if (request.startDate() != null) {
            travel.setStartDate(request.startDate());
        }
        if (request.endDate() != null) {
            travel.setEndDate(request.endDate());
        }
        if (request.basePrice() != null) {
            travel.setBasePrice(request.basePrice());
        }
    }

    public TravelDetailResponse toDetailResponse(Travel t) {
        // List<ImageResponse> images = t.getImages().stream()
        // .sorted(Comparator.comparingInt(TravelImage::getPosition))
        // .map(i -> new ImageResponse(i.getId(), imageUrl(i.getStorageKey()),
        // i.getAltText(), i.getPosition(), i.isCover()))
        // .toList();

        List<MediaResponse> images = new ArrayList<>();
        // String cover = images.stream().filter(MediaResponse::cover)
        // .map(MediaResponse::url).findFirst()
        // .orElse(images.isEmpty() ? null : images.get(0).url());

        return new TravelDetailResponse(
                t.getId(), t.getTitle(), t.getDescription(),
                t.getStartDate(), t.getEndDate(), t.getDurationInDays(),
                t.getBasePrice(), t.getDiscountPercent(), t.getFinalPrice(), t.getCurrency(),
                t.getStatus(), images,
                t.getDestinations().stream().map(this::toDestination).toList(),
                t.getTransportations().stream().map(this::toTransportation).toList(),
                t.getCreatedBy(), t.getUpdatedBy(), t.getCreatedAt(), t.getUpdatedAt());
    }

    public DestinationResponse toDestination(Destination d) {
        return new DestinationResponse(d.getId(), d.getCity(), d.getCountry(),
                d.getArrivalDate(), d.getDepartureDate(), d.getPosition(),
                d.getActivities().stream().map(this::toActivity).toList(),
                d.getAccommodations().stream().map(this::toAccommodation).toList());
    }

    public ActivityResponse toActivity(Activity a) {
        return new ActivityResponse(a.getId(), a.getName(), a.getDescription(),
                a.getActivityDate(), a.getPrice(), a.isOptional());
    }

    public AccommodationResponse toAccommodation(Accommodation a) {
        return new AccommodationResponse(a.getId(), a.getName(), a.getAddress(),
                a.getCheckIn(), a.getCheckOut(), a.getPrice());
    }

    public TransportationResponse toTransportation(Transportation t) {
        return new TransportationResponse(t.getId(), t.getType(), t.getOrigin(),
                t.getDestination(), t.getDepartureTime(), t.getArrivalTime(), t.getPrice());
    }
}