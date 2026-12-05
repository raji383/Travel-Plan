package travel_plan.travel.dto.response;


import java.util.Map;

public record ApiErrorResponse(
    String code,
    String message,
    Map<String, String> details
) {}