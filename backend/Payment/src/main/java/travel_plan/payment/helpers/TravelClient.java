package travel_plan.payment.helpers;

import java.util.UUID;

import org.springframework.stereotype.Component;

import feign.FeignException;
import lombok.RequiredArgsConstructor;
import travel_plan.payment.dto.feignclient.PaymentConfirmationRequest;
import travel_plan.payment.dto.feignclient.SubscriptionPaymentInfo;
import travel_plan.payment.dto.feignclient.TravelConfirmation;
import travel_plan.payment.exception.ApiException;

@Component
@RequiredArgsConstructor
public class TravelClient {

    private final TravelServiceFeignClient client;

    public SubscriptionPaymentInfo getPaymentInfo(UUID subscriptionId) {
        try {
            SubscriptionPaymentInfo info = client.getPaymentInfo(subscriptionId);
            if (info == null) {
                throw ApiException.serviceUnavailable("Travel service returned no subscription details");
            }
            return info;
        } catch (FeignException.NotFound e) {
            throw ApiException.notFound("Subscription not found");
        } catch (FeignException e) {
            throw ApiException.serviceUnavailable("Travel service is unavailable, try again");
        }
    }

    public TravelConfirmation confirm(UUID subscriptionId, UUID paymentId) {
        try {
            TravelConfirmation confirmation = client.confirm(
                    subscriptionId, new PaymentConfirmationRequest(paymentId));
            if (confirmation == null) {
                throw ApiException.serviceUnavailable("Travel service returned no payment confirmation");
            }
            return confirmation;
        } catch (FeignException.NotFound e) {
            return new TravelConfirmation(false, "Subscription not found");
        }
    }
}
