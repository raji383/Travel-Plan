package travel_plan.travel.controller;

import java.util.UUID;

import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import travel_plan.travel.dto.request.PaymentConfirmationRequest;
import travel_plan.travel.dto.response.PaymentConfirmationResponse;
import travel_plan.travel.dto.response.SubscriptionPaymentInfo;
import travel_plan.travel.service.SubscriptionService;

@RestController
@RequestMapping(path = "/internal/subscriptions", produces = MediaType.APPLICATION_JSON_VALUE)
@RequiredArgsConstructor
public class InternalSubscriptionController {

    private final SubscriptionService service;

    @GetMapping("/{id}/payment-info")
    public SubscriptionPaymentInfo paymentInfo(@PathVariable UUID id) {
        return service.paymentInfo(id);
    }

    @PostMapping(path = "/{id}/confirm", consumes = MediaType.APPLICATION_JSON_VALUE)
    public PaymentConfirmationResponse confirm(@PathVariable UUID id,
            @RequestBody @Valid PaymentConfirmationRequest request) {
        boolean confirmed = service.confirmPayment(id, request.paymentId().toString());
        return new PaymentConfirmationResponse(confirmed,
                confirmed ? null : "Subscription is no longer waiting for payment");
    }
}
