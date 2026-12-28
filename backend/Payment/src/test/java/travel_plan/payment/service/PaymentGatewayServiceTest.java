package travel_plan.payment.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import travel_plan.payment.dto.request.CreatePaymentGatewayRequest;
import travel_plan.payment.dto.request.UpdatePaymentGatewayRequest;
import travel_plan.payment.dto.response.PaymentGatewayResponse;
import travel_plan.payment.exception.ApiException;
import travel_plan.payment.model.PaymentGateway;
import travel_plan.payment.model.enums.PaymentEnvironment;
import travel_plan.payment.model.enums.PaymentProvider;
import travel_plan.payment.repository.PaymentGatewayRepository;

@ExtendWith(MockitoExtension.class)
class PaymentGatewayServiceTest {

    private static final UUID GATEWAY_ID =
            UUID.fromString("b10ca6c8-e405-4d7f-9f31-70550e6316b2");
    private static final LocalDateTime CREATED_AT =
            LocalDateTime.parse("2026-01-01T10:00:00");
    private static final LocalDateTime UPDATED_AT =
            LocalDateTime.parse("2026-01-02T10:00:00");

    @Mock
    private PaymentGatewayRepository repository;

    @InjectMocks
    private PaymentGatewayService service;

    @Test
    void createsGatewayWithDisabledDefault() {
        when(repository.save(any(PaymentGateway.class))).thenAnswer(invocation -> {
            PaymentGateway saved = invocation.getArgument(0);
            saved.setId(GATEWAY_ID);
            saved.setCreatedAt(CREATED_AT);
            saved.setUpdatedAt(UPDATED_AT);
            return saved;
        });

        PaymentGatewayResponse response = service.create(new CreatePaymentGatewayRequest(
                PaymentProvider.CARD,
                "PayPal Gateway",
                PaymentEnvironment.SANDBOX,
                null));

        assertThat(response.id()).isEqualTo(GATEWAY_ID);
        assertThat(response.provider()).isEqualTo(PaymentProvider.CARD);
        assertThat(response.displayName()).isEqualTo("PayPal Gateway");
        assertThat(response.environment()).isEqualTo(PaymentEnvironment.SANDBOX);
        assertThat(response.enabled()).isFalse();
        assertThat(response.createdAt()).isEqualTo(CREATED_AT);
        assertThat(response.updatedAt()).isEqualTo(UPDATED_AT);
    }

    @Test
    void createsEnabledGatewayWhenRequested() {
        when(repository.save(any(PaymentGateway.class))).thenAnswer(invocation -> {
            PaymentGateway saved = invocation.getArgument(0);
            saved.setId(GATEWAY_ID);
            return saved;
        });

        PaymentGatewayResponse response = service.create(new CreatePaymentGatewayRequest(
                PaymentProvider.PAYPAL,
                "PayPal",
                PaymentEnvironment.PRODUCTION,
                true));

        assertThat(response.enabled()).isTrue();
        assertThat(response.provider()).isEqualTo(PaymentProvider.PAYPAL);
    }

    @Test
    void updatesExistingGateway() {
        PaymentGateway existing = gateway();
        when(repository.findById(GATEWAY_ID)).thenReturn(Optional.of(existing));
        when(repository.save(any(PaymentGateway.class))).thenAnswer(invocation -> invocation.getArgument(0));

        PaymentGatewayResponse response = service.update(
                GATEWAY_ID,
                new UpdatePaymentGatewayRequest(
                        PaymentProvider.PAYPAL,
                        "PayPal live",
                        PaymentEnvironment.PRODUCTION,
                        true));

        assertThat(response.provider()).isEqualTo(PaymentProvider.PAYPAL);
        assertThat(response.displayName()).isEqualTo("PayPal live");
        assertThat(response.environment()).isEqualTo(PaymentEnvironment.PRODUCTION);
        assertThat(response.enabled()).isTrue();
        verify(repository).save(existing);
    }

    @Test
    void getsGatewayById() {
        PaymentGateway existing = gateway();
        when(repository.findById(GATEWAY_ID)).thenReturn(Optional.of(existing));

        PaymentGatewayResponse response = service.getById(GATEWAY_ID);

        assertThat(response.id()).isEqualTo(GATEWAY_ID);
        assertThat(response.displayName()).isEqualTo("PayPal Gateway");
    }

    @Test
    void getsAllGateways() {
        PaymentGateway first = gateway();
        PaymentGateway second = gateway();
        second.setProvider(PaymentProvider.PAYPAL);
        second.setDisplayName("PayPal");
        when(repository.findAll()).thenReturn(List.of(first, second));

        List<PaymentGatewayResponse> responses = service.getAll();

        assertThat(responses).extracting(PaymentGatewayResponse::provider)
                .containsExactly(PaymentProvider.CARD, PaymentProvider.PAYPAL);
    }

    @Test
    void deletesExistingGateway() {
        PaymentGateway existing = gateway();
        when(repository.findById(GATEWAY_ID)).thenReturn(Optional.of(existing));

        service.delete(GATEWAY_ID);

        verify(repository).delete(existing);
    }

    @Test
    void throwsNotFoundWhenGatewayDoesNotExist() {
        when(repository.findById(GATEWAY_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getById(GATEWAY_ID))
                .isInstanceOf(ApiException.class)
                .satisfies(exception -> {
                    ApiException apiException = (ApiException) exception;
                    assertThat(apiException.getStatus()).isEqualTo(HttpStatus.NOT_FOUND);
                    assertThat(apiException.getMessage()).isEqualTo("Payment gateway not found ");
                });
    }

    private PaymentGateway gateway() {
        PaymentGateway gateway = new PaymentGateway();
        gateway.setId(GATEWAY_ID);
        gateway.setProvider(PaymentProvider.CARD);
        gateway.setDisplayName("PayPal Gateway");
        gateway.setEnvironment(PaymentEnvironment.SANDBOX);
        gateway.setEnabled(false);
        gateway.setCreatedAt(CREATED_AT);
        gateway.setUpdatedAt(UPDATED_AT);
        return gateway;
    }
}
