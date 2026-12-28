package travel_plan.payment.controller;

import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;
import travel_plan.payment.dto.request.CreatePaymentRequest;
import travel_plan.payment.dto.request.ProviderOption;
import travel_plan.payment.dto.response.PaymentResponse;
import travel_plan.payment.dto.response.PaymentStatsResponse;
import travel_plan.payment.exception.ApiException;
import travel_plan.payment.service.PaymentService;

@RestController
@RequestMapping("/api/payments")
public class PaymentController {

    private final PaymentService service;

    public PaymentController(PaymentService service) {
        this.service = service;
    }

    @GetMapping("/providers")
    public List<ProviderOption> providers() {
        return service.availableProviders();
    }

    @GetMapping
    public List<PaymentResponse> mine(
            @RequestHeader(name = "X-Authenticated-User-Id", required = false) String userId) {
        return service.listMine(requireUserId(userId));
    }

    @GetMapping("/me/stats")
    public PaymentStatsResponse myStats(
            @RequestHeader(name = "X-Authenticated-User-Id", required = false) String userId) {
        return service.statsMine(requireUserId(userId));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public PaymentResponse create(
            @RequestHeader(name = "X-Authenticated-User-Id", required = false) String userId,
            @RequestBody @Valid CreatePaymentRequest request) {
        return service.createPayment(requireUserId(userId), request);
    }

    @GetMapping("/{id}")
    public PaymentResponse get(
            @PathVariable UUID id,
            @RequestHeader(name = "X-Authenticated-User-Id", required = false) String userId,
            @RequestHeader(name = "X-Authenticated-Role", required = false) String role) {
        return service.get(id, requireUserId(userId), "ADMIN".equalsIgnoreCase(role));
    }

    @PostMapping("/{id}/confirm")
    public PaymentResponse confirm(
            @PathVariable UUID id,
            @RequestHeader(name = "X-Authenticated-User-Id", required = false) String userId) {
        return service.capture(id, requireUserId(userId));
    }

    private static String requireUserId(String userId) {
        if (userId == null || userId.isBlank()) {
            throw ApiException.unauthorized("Authentication required");
        }
        return userId;
    }
}
