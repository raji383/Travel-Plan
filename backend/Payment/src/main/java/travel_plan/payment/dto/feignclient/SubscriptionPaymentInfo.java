package travel_plan.payment.dto.feignclient;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record SubscriptionPaymentInfo(UUID subscriptionId, UUID travelId, String travelerId,
                                      String status, BigDecimal amount, String currency,
                                      Instant expiresAt,String managerId, LocalDate travelEndDate) {}