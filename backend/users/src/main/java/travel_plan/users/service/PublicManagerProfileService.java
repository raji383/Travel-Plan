package travel_plan.users.service;

import java.util.UUID;

import org.springframework.stereotype.Service;

import lombok.RequiredArgsConstructor;
import travel_plan.users.client.TravelManagerEligibilityClient;
import travel_plan.users.dto.response.PublicManagerProfileResponse;
import travel_plan.users.exception.ApiException;
import travel_plan.users.model.Role;
import travel_plan.users.repository.UserRepository;

@Service
@RequiredArgsConstructor
public class PublicManagerProfileService {
    private final UserRepository userRepository;
    private final TravelManagerEligibilityClient travelClient;

    public PublicManagerProfileResponse getProfile(UUID id) {
        var user = userRepository.findById(id)
                .filter(candidate -> candidate.isEnabled())
                .orElseThrow(() -> ApiException.notFound("Manager not found"));

        boolean isManager = user.getRole() == Role.TRAVEL_MANAGER
                || (user.getRole() == Role.ADMIN && travelClient.hasPublishedTravels(id));
        if (!isManager) {
            throw ApiException.notFound("Manager not found");
        }
        return PublicManagerProfileResponse.from(user);
    }
}
