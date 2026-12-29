package travel_plan.feedback.dto.response;

import java.util.List;

public record ManagerRatingsResponse(
        Double average,
        long count,
        List<ManagerRatingItem> ratings,
        int page,
        int size,
        long totalPages) {}
