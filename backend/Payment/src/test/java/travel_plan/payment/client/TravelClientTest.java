package travel_plan.payment.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import feign.FeignException;
import feign.Request;
import feign.Response;
import travel_plan.payment.dto.feignclient.PaymentConfirmationRequest;
import travel_plan.payment.dto.feignclient.SubscriptionPaymentInfo;
import travel_plan.payment.dto.feignclient.TravelConfirmation;
import travel_plan.payment.exception.ApiException;

@ExtendWith(MockitoExtension.class)
class TravelClientTest {

    private static final UUID SUBSCRIPTION_ID = UUID.randomUUID();
    private static final UUID PAYMENT_ID = UUID.randomUUID();

    @Mock
    private TravelServiceFeignClient feignClient;

    private TravelClient client;

    @BeforeEach
    void setUp() {
        client = new TravelClient(feignClient);
    }

    @Test
    void delegatesPaymentInfoAndConfirmationToFeign() {
        var info = new SubscriptionPaymentInfo(SUBSCRIPTION_ID, UUID.randomUUID(), "traveler-1",
                "PENDING_PAYMENT", new BigDecimal("10.00"), "USD", Instant.now(), "manager-1",
                java.time.LocalDate.of(2027, 6, 1));
        var confirmation = new TravelConfirmation(true, null);
        when(feignClient.getPaymentInfo(SUBSCRIPTION_ID)).thenReturn(info);
        when(feignClient.confirm(SUBSCRIPTION_ID, new PaymentConfirmationRequest(PAYMENT_ID)))
                .thenReturn(confirmation);

        assertThat(client.getPaymentInfo(SUBSCRIPTION_ID)).isEqualTo(info);
        assertThat(client.confirm(SUBSCRIPTION_ID, PAYMENT_ID)).isEqualTo(confirmation);
    }

    @Test
    void mapsMissingSubscriptionsToNotFoundForPaymentInfo() {
        when(feignClient.getPaymentInfo(SUBSCRIPTION_ID)).thenThrow(notFound());

        assertThatThrownBy(() -> client.getPaymentInfo(SUBSCRIPTION_ID))
                .isInstanceOf(ApiException.class)
                .satisfies(error -> assertThat(((ApiException) error).getStatus())
                        .isEqualTo(HttpStatus.NOT_FOUND));
    }

    @Test
    void mapsTravelOutagesAndEmptyResponsesToExplicitErrors() {
        when(feignClient.getPaymentInfo(SUBSCRIPTION_ID)).thenThrow(serviceUnavailable());

        assertThatThrownBy(() -> client.getPaymentInfo(SUBSCRIPTION_ID))
                .isInstanceOf(ApiException.class)
                .satisfies(error -> assertThat(((ApiException) error).getStatus())
                        .isEqualTo(HttpStatus.SERVICE_UNAVAILABLE));

        doReturn(null).when(feignClient).getPaymentInfo(SUBSCRIPTION_ID);
        assertThatThrownBy(() -> client.getPaymentInfo(SUBSCRIPTION_ID))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("no subscription details");

        when(feignClient.confirm(SUBSCRIPTION_ID, new PaymentConfirmationRequest(PAYMENT_ID)))
                .thenReturn(null);
        assertThatThrownBy(() -> client.confirm(SUBSCRIPTION_ID, PAYMENT_ID))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("no payment confirmation");
    }

    @Test
    void treatsDeletedSubscriptionsAsDeclinedPaymentConfirmations() {
        when(feignClient.confirm(SUBSCRIPTION_ID, new PaymentConfirmationRequest(PAYMENT_ID)))
                .thenThrow(notFound());

        assertThat(client.confirm(SUBSCRIPTION_ID, PAYMENT_ID))
                .isEqualTo(new TravelConfirmation(false, "Subscription not found"));
    }

    private static FeignException.NotFound notFound() {
        return new FeignException.NotFound("not found", request(), new byte[0], Map.of());
    }

    private static FeignException serviceUnavailable() {
        Response response = Response.builder().status(503).request(request()).build();
        return FeignException.errorStatus("TravelServiceFeignClient#getPaymentInfo", response);
    }

    private static Request request() {
        return Request.create(Request.HttpMethod.GET, "http://travel.test",
                Map.of(), new byte[0], StandardCharsets.UTF_8);
    }
}
