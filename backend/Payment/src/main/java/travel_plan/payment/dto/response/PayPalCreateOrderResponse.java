package travel_plan.payment.dto.response;


import java.util.List;

public record PayPalCreateOrderResponse(
    String id,
    String status,
    List<Link> links
) {
    public record Link(
        String href,
        String rel,
        String method
    ) {}
}