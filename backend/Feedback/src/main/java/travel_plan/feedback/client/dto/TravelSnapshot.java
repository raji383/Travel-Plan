package travel_plan.feedback.client.dto;

import java.time.LocalDate;
import java.util.UUID;

public record TravelSnapshot(
        UUID id,
        String title,
        LocalDate startDate,
        LocalDate endDate,
        String status,
        String createdBy
) {}