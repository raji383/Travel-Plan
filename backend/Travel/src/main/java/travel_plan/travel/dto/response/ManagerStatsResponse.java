package travel_plan.travel.dto.response;

public record ManagerStatsResponse(
        long publishedTravels,
        long completedTravels,
        long travelersServed,
        long organizedTravels,
        long cancelledTravels) {}
