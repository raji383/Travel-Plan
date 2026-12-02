package travel_plan.travel.dto.response;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

import travel_plan.travel.model.enums.TransportType;

public record TransportationResponse(
        UUID id,
        TransportType type,
        String origin,
        String destination,
        LocalDateTime departureTime,
        LocalDateTime arrivalTime,
        BigDecimal price
) {}