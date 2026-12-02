package travel_plan.travel.mapper;

import java.math.BigDecimal;

import org.springframework.stereotype.Component;

import travel_plan.travel.dto.request.CreateTravelRequest;
import travel_plan.travel.dto.request.UpdateTravelRequest;
import travel_plan.travel.dto.response.TravelResponse;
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
}