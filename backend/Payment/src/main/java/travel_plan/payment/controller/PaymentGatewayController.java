package travel_plan.payment.controller;

import java.util.List;
import java.util.UUID;

import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;
import travel_plan.payment.dto.request.CreatePaymentGatewayRequest;
import travel_plan.payment.dto.request.UpdatePaymentGatewayRequest;
import travel_plan.payment.dto.response.PaymentGatewayResponse;
import travel_plan.payment.service.PaymentGatewayService;

import org.springframework.http.HttpStatus;

@RestController
@RequestMapping("/api/payment-gateway")
public class PaymentGatewayController {
    private final PaymentGatewayService service;

    public PaymentGatewayController(PaymentGatewayService service) {
        this.service = service;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public PaymentGatewayResponse createPaymentGateway(@RequestBody @Valid CreatePaymentGatewayRequest request) {
        return service.create(request);
    }

    @GetMapping
    public List<PaymentGatewayResponse> getallPaymentGateways() {
        return service.getAll();
    }

    @GetMapping("/{id}")
    public PaymentGatewayResponse getPaymentGateways(@PathVariable UUID id) {
        return service.getById(id);
    }

    @PutMapping("/{id}")
    public PaymentGatewayResponse updatePaymentGateway(@PathVariable UUID id,
            @RequestBody @Valid UpdatePaymentGatewayRequest request) {
        return service.update(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deletePaymentGateway(@PathVariable UUID id) {
        service.delete(id);
    }

}