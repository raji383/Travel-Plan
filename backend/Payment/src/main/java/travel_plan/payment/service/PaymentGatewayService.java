package travel_plan.payment.service;

import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import travel_plan.payment.dto.request.CreatePaymentGatewayRequest;
import travel_plan.payment.dto.request.UpdatePaymentGatewayRequest;
import travel_plan.payment.dto.response.PaymentGatewayResponse;
import travel_plan.payment.exception.ApiException;
import travel_plan.payment.model.PaymentGateway;
import travel_plan.payment.repository.PaymentGatewayRepository;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional
public class PaymentGatewayService {

    private final PaymentGatewayRepository repository;

    // 1. CREATE
    public PaymentGatewayResponse create(
            CreatePaymentGatewayRequest request) {

        PaymentGateway gateway = new PaymentGateway();

        gateway.setProvider(request.provider());
        gateway.setDisplayName(request.displayName());
        gateway.setEnvironment(request.environment());

        gateway.setEnabled(
                Boolean.TRUE.equals(request.enabled()));

        PaymentGateway saved = repository.save(gateway);

        return toResponse(saved);
    }

    // 2. UPDATE
    public PaymentGatewayResponse update(
            UUID id,
            UpdatePaymentGatewayRequest request) {

        PaymentGateway gateway = findGatewayById(id);

        gateway.setProvider(request.provider());
        gateway.setDisplayName(request.displayName());
        gateway.setEnvironment(request.environment());
        gateway.setEnabled(request.enabled());

        PaymentGateway updated = repository.save(gateway);

        return toResponse(updated);
    }

    // 3. GET BY ID
    @Transactional(readOnly = true)
    public PaymentGatewayResponse getById(UUID id) {

        PaymentGateway gateway = findGatewayById(id);

        return toResponse(gateway);
    }

    // 4. GET ALL
    @Transactional(readOnly = true)
    public List<PaymentGatewayResponse> getAll() {

        return repository.findAll()
                .stream()
                .map(this::toResponse)
                .toList();
    }

    // 5. DELETE
    public void delete(UUID id) {

        PaymentGateway gateway = findGatewayById(id);

        repository.delete(gateway);
    }

    // HELPER: FIND BY ID
    private PaymentGateway findGatewayById(UUID id) {

        return repository.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Payment gateway not found "));
    }

    // HELPER: ENTITY TO RESPONSE DTO
    private PaymentGatewayResponse toResponse(
            PaymentGateway gateway) {

        return new PaymentGatewayResponse(
                gateway.getId(),
                gateway.getProvider(),
                gateway.getDisplayName(),
                gateway.getEnvironment(),
                gateway.isEnabled(),
                gateway.getCreatedAt(),
                gateway.getUpdatedAt());
    }
}