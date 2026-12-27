package travel_plan.payment.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import travel_plan.payment.dto.request.CreatePaymentGatewayRequest;
import travel_plan.payment.dto.request.UpdatePaymentGatewayRequest;
import travel_plan.payment.dto.response.PaymentGatewayResponse;
import travel_plan.payment.exception.ApiException;
import travel_plan.payment.exception.GlobalExceptionHandler;
import travel_plan.payment.model.enums.PaymentEnvironment;
import travel_plan.payment.model.enums.PaymentProvider;
import travel_plan.payment.service.PaymentGatewayService;

@ExtendWith(MockitoExtension.class)
class PaymentGatewayControllerTest {

    private static final UUID GATEWAY_ID =
            UUID.fromString("b10ca6c8-e405-4d7f-9f31-70550e6316b2");

    @Mock
    private PaymentGatewayService service;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new PaymentGatewayController(service))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void supportsPaymentGatewayCrudEndpoints() throws Exception {
        PaymentGatewayResponse response = response();
        when(service.create(any(CreatePaymentGatewayRequest.class))).thenReturn(response);
        when(service.getAll()).thenReturn(List.of(response));
        when(service.getById(GATEWAY_ID)).thenReturn(response);
        when(service.update(any(UUID.class), any(UpdatePaymentGatewayRequest.class))).thenReturn(response);

        mockMvc.perform(post("/api/payment-gateway")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"provider":"CARD","displayName":"Card Gateway","environment":"SANDBOX","enabled":true}
                        """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(GATEWAY_ID.toString()))
                .andExpect(jsonPath("$.provider").value("CARD"));

        mockMvc.perform(get("/api/payment-gateway"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].displayName").value("Card Gateway"));

        mockMvc.perform(get("/api/payment-gateway/{id}", GATEWAY_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.environment").value("SANDBOX"));

        mockMvc.perform(put("/api/payment-gateway/{id}", GATEWAY_ID)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"provider":"CARD","displayName":"Card Gateway","environment":"SANDBOX","enabled":true}
                        """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.enabled").value(true));

        mockMvc.perform(delete("/api/payment-gateway/{id}", GATEWAY_ID))
                .andExpect(status().isNoContent());

        verify(service).create(any(CreatePaymentGatewayRequest.class));
        verify(service).getAll();
        verify(service).getById(GATEWAY_ID);
        verify(service).update(any(UUID.class), any(UpdatePaymentGatewayRequest.class));
        verify(service).delete(GATEWAY_ID);
    }

    @Test
    void returnsValidationErrorsForInvalidCreateRequests() throws Exception {
        mockMvc.perform(post("/api/payment-gateway")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"provider":null,"displayName":" ","environment":null,"enabled":false}
                        """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.message").isNotEmpty());
    }

    @Test
    void rejectsStripeBecauseThereIsNoStripeProvider() throws Exception {
        mockMvc.perform(post("/api/payment-gateway")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"provider":"STRIPE","displayName":"Stripe","environment":"SANDBOX","enabled":true}
                        """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void returnsApiErrorsFromTheService() throws Exception {
        when(service.getById(GATEWAY_ID))
                .thenThrow(ApiException.notFound("Payment gateway not found"));

        mockMvc.perform(get("/api/payment-gateway/{id}", GATEWAY_ID))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value("NOT_FOUND"))
                .andExpect(jsonPath("$.code").value("NOT_FOUND"))
                .andExpect(jsonPath("$.message").value("Payment gateway not found"));
    }

    private PaymentGatewayResponse response() {
        LocalDateTime timestamp = LocalDateTime.parse("2026-01-01T10:00:00");
        return new PaymentGatewayResponse(
                GATEWAY_ID,
                PaymentProvider.CARD,
                "Card Gateway",
                PaymentEnvironment.SANDBOX,
                true,
                timestamp,
                timestamp);
    }
}
