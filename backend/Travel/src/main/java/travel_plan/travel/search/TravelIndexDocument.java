package travel_plan.travel.search;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import lombok.Data;

@Data
public class TravelIndexDocument {

    private UUID id;
    private String title;
    private String description;
    private String status;
    private LocalDate startDate;
    private LocalDate endDate;
    private BigDecimal basePrice;
    private BigDecimal discountPercent;
    private BigDecimal finalPrice;
    private String currency;
    private Instant createdAt;
    private List<String> destinationCities;
    private List<String> destinationCountries;
    private List<UUID> destinationIds;
    private List<String> transportTypes;
    private List<String> transportOrigins;
    private List<String> transportDestinations;
    private List<String> activityNames;
    private List<String> activityDescriptions;
    private List<String> accommodationNames;
    private List<String> accommodationAddresses;
}
