package travel_plan.feedback.dto.response;

import java.time.Instant;

public record ManagerRatingItem(int rating, String comment, String travelTitle, Instant date) {}
