package travel_plan.travel.dto.response;

import java.math.BigDecimal;
import java.util.UUID;

import travel_plan.travel.model.enums.TravelStatus;

public record AdminTravelRankingResponse(
        UUID travelId,
        String title,
        TravelStatus status,
        long confirmedSubscribers,
        int capacity,
        BigDecimal occupancyRate,
        BigDecimal rankingScore) {}
