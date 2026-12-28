package travel_plan.users.service;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import travel_plan.users.dto.response.RoleChangeRequestResponse;
import travel_plan.users.dto.response.UserResponse;
import travel_plan.users.exception.ApiException;
import travel_plan.users.model.Role;
import travel_plan.users.model.RoleChangeRequest;
import travel_plan.users.model.User;
import travel_plan.users.repository.RoleChangeRequestRepository;
import travel_plan.users.repository.UserRepository;

@Service
public class RoleChangeRequestService {
    private final RoleChangeRequestRepository requests;
    private final UserRepository users;
    private final AuthStateService authStateService;

    public RoleChangeRequestService(RoleChangeRequestRepository requests, UserRepository users,
            AuthStateService authStateService) {
        this.requests = requests;
        this.users = users;
        this.authStateService = authStateService;
    }

    @Transactional
    public RoleChangeRequestResponse submit(UUID travelerId) {
        User user = findUser(travelerId);
        if (user.getRole() != Role.TRAVELER) throw ApiException.conflict("Only travelers can request this role");
        var existing = requests.findByTravelerId(travelerId);
        if (existing.isPresent()) {
            if (existing.get().getStatus() == RoleChangeRequest.Status.PENDING)
                throw ApiException.conflict("A role change request is already pending");
            requests.delete(existing.get());
            requests.flush();
        }
        RoleChangeRequest request = new RoleChangeRequest();
        request.setTravelerId(travelerId);
        return response(requests.save(request));
    }

    public RoleChangeRequestResponse getMine(UUID travelerId) {
        return requests.findByTravelerId(travelerId).map(this::response).orElse(null);
    }

    public List<RoleChangeRequestResponse> getAll() {
        return requests.findAllByOrderByCreatedAtDesc().stream().map(this::response).toList();
    }

    @Transactional
    public RoleChangeRequestResponse review(UUID requestId, boolean approve) {
        RoleChangeRequest request = requests.findById(requestId)
                .orElseThrow(() -> ApiException.notFound("Role change request not found"));
        if (request.getStatus() != RoleChangeRequest.Status.PENDING)
            throw ApiException.conflict("This request has already been reviewed");
        User user = users.findById(request.getTravelerId()).orElse(null);
        if (user == null) {
            if (approve) {
                throw ApiException.conflict("Cannot approve a request for a deleted traveler");
            }
            request.setStatus(RoleChangeRequest.Status.REJECTED);
            request.setReviewedAt(Instant.now());
            return response(requests.save(request));
        }
        if (approve) {
            user.setRole(Role.TRAVEL_MANAGER);
            user.setTokenVersion(user.getTokenVersion() + 1);
            users.save(user);
        }
        request.setStatus(approve ? RoleChangeRequest.Status.APPROVED : RoleChangeRequest.Status.REJECTED);
        request.setReviewedAt(Instant.now());
        if (approve) {
            UUID userId = user.getId();
            String role = user.getRole().name();
            int version = user.getTokenVersion();
            authStateService.afterCommit(() -> authStateService.syncActiveUser(userId, role, version));
        }
        return response(requests.save(request));
    }

    private RoleChangeRequestResponse response(RoleChangeRequest request) {
        User user = users.findById(request.getTravelerId()).orElse(null);
        return RoleChangeRequestResponse.from(request, user == null ? null : UserResponse.from(user));
    }

    private User findUser(UUID id) {
        return users.findById(id).orElseThrow(() -> ApiException.notFound("User not found"));
    }
}
