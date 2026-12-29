package travel_plan.travel.controller;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import lombok.RequiredArgsConstructor;
import travel_plan.travel.dto.response.AdminTravelRankingResponse;
import travel_plan.travel.exceptions.ApiException;
import travel_plan.travel.model.Travel;
import travel_plan.travel.model.enums.SubscriptionStatus;
import travel_plan.travel.model.enums.TravelStatus;
import travel_plan.travel.repository.SubscriptionRepository;
import travel_plan.travel.repository.TravelRepository;

@RestController
@RequestMapping("/api/travels/admin")
@RequiredArgsConstructor
public class AdminTravelRankingController {

    private static final BigDecimal SUBSCRIBER_WEIGHT = new BigDecimal("0.70");
    private static final BigDecimal OCCUPANCY_WEIGHT = new BigDecimal("0.30");

    private final TravelRepository travelRepository;
    private final SubscriptionRepository subscriptionRepository;

    @GetMapping("/rankings")
    public List<AdminTravelRankingResponse> rankings(
            @RequestHeader(name = "X-Authenticated-Role", required = false) String role) {
        if (!"ADMIN".equalsIgnoreCase(role)) {
            throw ApiException.forbidden("Admin access required");
        }

        Map<UUID, Long> subscribersByTravel = subscriptionRepository
                .countConfirmedSubscribersByTravel(SubscriptionStatus.CONFIRMED).stream()
                .collect(Collectors.toMap(
                        SubscriptionRepository.ConfirmedSubscriberCount::getTravelId,
                        SubscriptionRepository.ConfirmedSubscriberCount::getSubscriberCount));

        List<Travel> travels = travelRepository.findAll().stream()
                .filter(travel -> travel.getStatus() != TravelStatus.DRAFT
                        && travel.getStatus() != TravelStatus.CANCELLED)
                .toList();
        long maxSubscribers = travels.stream()
                .mapToLong(travel -> subscribersByTravel.getOrDefault(travel.getId(), 0L))
                .max().orElse(0L);

        return travels.stream()
                .map(travel -> toRanking(travel,
                        subscribersByTravel.getOrDefault(travel.getId(), 0L), maxSubscribers))
                .sorted((left, right) -> {
                    int scoreOrder = right.rankingScore().compareTo(left.rankingScore());
                    if (scoreOrder != 0) return scoreOrder;
                    int subscribersOrder = Long.compare(right.confirmedSubscribers(), left.confirmedSubscribers());
                    if (subscribersOrder != 0) return subscribersOrder;
                    int occupancyOrder = right.occupancyRate().compareTo(left.occupancyRate());
                    return occupancyOrder != 0 ? occupancyOrder : left.title().compareToIgnoreCase(right.title());
                })
                .toList();
    }

    private AdminTravelRankingResponse toRanking(Travel travel, long confirmedSubscribers, long maxSubscribers) {
        BigDecimal occupancy = travel.getCapacity() <= 0
                ? BigDecimal.ZERO
                : BigDecimal.valueOf(confirmedSubscribers)
                        .divide(BigDecimal.valueOf(travel.getCapacity()), 4, RoundingMode.HALF_UP)
                        .min(BigDecimal.ONE);
        BigDecimal subscriberScore = maxSubscribers == 0
                ? BigDecimal.ZERO
                : BigDecimal.valueOf(confirmedSubscribers)
                        .divide(BigDecimal.valueOf(maxSubscribers), 4, RoundingMode.HALF_UP);
        BigDecimal score = subscriberScore.multiply(SUBSCRIBER_WEIGHT)
                .add(occupancy.multiply(OCCUPANCY_WEIGHT))
                .multiply(BigDecimal.valueOf(100))
                .setScale(2, RoundingMode.HALF_UP);

        return new AdminTravelRankingResponse(
                travel.getId(), travel.getTitle(), travel.getStatus(), confirmedSubscribers,
                travel.getCapacity(), occupancy.multiply(BigDecimal.valueOf(100)).setScale(2, RoundingMode.HALF_UP),
                score);
    }
}
