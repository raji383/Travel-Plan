package travel_plan.payment.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.http.HttpStatus;

import travel_plan.payment.config.PaymentProperties;
import travel_plan.payment.dto.feignclient.RefundOutcome;
import travel_plan.payment.dto.feignclient.ReleaseSubscriptionRequest;
import travel_plan.payment.exception.ApiException;
import travel_plan.payment.service.PaymentService;

@ExtendWith(MockitoExtension.class)
class InternalPaymentControllerTest {

    private static final UUID SUBSCRIPTION_ID = UUID.randomUUID();
    private static final String TOKEN = "shared-secret";

    @Mock
    private PaymentService paymentService;

    private InternalPaymentController controller;

    @BeforeEach
    void setUp() {
        PaymentProperties properties = new PaymentProperties(null, null, null, TOKEN, 0, null);
        controller = new InternalPaymentController(paymentService, properties);
    }

    @Test
    void releasesSubscriptionWithProvidedReason() {
        when(paymentService.releaseSubscription(SUBSCRIPTION_ID, "TRAVEL_CANCELLED"))
                .thenReturn(RefundOutcome.REFUNDED);

        var response = controller.release(SUBSCRIPTION_ID, TOKEN,
                new ReleaseSubscriptionRequest("TRAVEL_CANCELLED"));

        assertThat(response.outcome()).isEqualTo(RefundOutcome.REFUNDED);
        verify(paymentService).releaseSubscription(SUBSCRIPTION_ID, "TRAVEL_CANCELLED");
    }

    @Test
    void usesDefaultReasonForMissingOrBlankRequest() {
        when(paymentService.releaseSubscription(SUBSCRIPTION_ID, "SUBSCRIPTION_CANCELLED"))
                .thenReturn(RefundOutcome.UNPAID_CANCELLED);

        controller.release(SUBSCRIPTION_ID, TOKEN, null);
        controller.release(SUBSCRIPTION_ID, TOKEN, new ReleaseSubscriptionRequest("  "));

        org.mockito.Mockito.verify(paymentService, org.mockito.Mockito.times(2))
                .releaseSubscription(SUBSCRIPTION_ID, "SUBSCRIPTION_CANCELLED");
    }

    @Test
    void rejectsMissingAndMismatchedInternalTokens() {
        assertThatThrownBy(() -> controller.release(SUBSCRIPTION_ID, null, null))
                .isInstanceOf(ApiException.class)
                .satisfies(error -> assertThat(((ApiException) error).getStatus())
                        .isEqualTo(HttpStatus.UNAUTHORIZED));
        assertThatThrownBy(() -> controller.release(SUBSCRIPTION_ID, "wrong", null))
                .isInstanceOf(ApiException.class)
                .satisfies(error -> assertThat(((ApiException) error).getStatus())
                        .isEqualTo(HttpStatus.FORBIDDEN));
    }

        @Test
        void rejectsRequestsWhenInternalTokenIsNotConfigured() {
                PaymentProperties properties = new PaymentProperties(null, null, null, " ", 0, null);
                InternalPaymentController unconfigured = new InternalPaymentController(paymentService, properties);

                assertThatThrownBy(() -> unconfigured.release(SUBSCRIPTION_ID, TOKEN, null))
                                .isInstanceOf(ApiException.class)
                                .satisfies(error -> assertThat(((ApiException) error).getStatus())
                                                .isEqualTo(HttpStatus.UNAUTHORIZED));
        }
}