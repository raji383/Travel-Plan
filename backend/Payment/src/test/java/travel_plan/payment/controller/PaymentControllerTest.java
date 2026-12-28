package travel_plan.payment.controller;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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

import travel_plan.payment.dto.request.CreatePaymentRequest;
import travel_plan.payment.dto.response.PaymentStatsResponse;
import travel_plan.payment.exception.GlobalExceptionHandler;
import travel_plan.payment.service.PaymentService;

@ExtendWith(MockitoExtension.class)
class PaymentControllerTest {

    @Mock
    private PaymentService service;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new PaymentController(service))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void returnsTheCurrentTravelersPayments() throws Exception {
        when(service.listMine("traveler-1")).thenReturn(List.of());

        mockMvc.perform(get("/api/payments")
                .header("X-Authenticated-User-Id", "traveler-1"))
                .andExpect(status().isOk());

        verify(service).listMine("traveler-1");
    }

    @Test
    void rejectsPaymentRequestsWithoutAnAuthenticatedUser() throws Exception {
        mockMvc.perform(get("/api/payments"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void returnsStatsForTheAuthenticatedUserOnly() throws Exception {
        when(service.statsMine("traveler-2")).thenReturn(new PaymentStatsResponse(null));

        mockMvc.perform(get("/api/payments/me/stats")
                .header("X-Authenticated-User-Id", "traveler-2"))
                .andExpect(status().isOk());

        verify(service).statsMine("traveler-2");
    }

    @Test
    void rejectsStatsRequestsWithoutAnAuthenticatedUser() throws Exception {
        mockMvc.perform(get("/api/payments/me/stats"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void createsPaymentWithGatewayIdentity() throws Exception {
        UUID subscriptionId = UUID.randomUUID();
        when(service.createPayment(org.mockito.ArgumentMatchers.eq("traveler-1"),
                org.mockito.ArgumentMatchers.any(CreatePaymentRequest.class)))
                .thenReturn(null);

        mockMvc.perform(post("/api/payments")
                .header("X-Authenticated-User-Id", "traveler-1")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"subscriptionId":"%s","method":"PAYPAL","provider":"PAYPAL"}
                        """.formatted(subscriptionId)))
                .andExpect(status().isCreated());

        verify(service).createPayment(org.mockito.ArgumentMatchers.eq("traveler-1"),
                org.mockito.ArgumentMatchers.any(CreatePaymentRequest.class));
    }
}
