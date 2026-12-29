package travel_plan.users.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.http.HttpStatus;

import travel_plan.users.exception.ApiException;
import travel_plan.users.model.Role;
import travel_plan.users.model.RoleChangeRequest;
import travel_plan.users.model.User;
import travel_plan.users.repository.RoleChangeRequestRepository;
import travel_plan.users.repository.UserRepository;

@ExtendWith(MockitoExtension.class)
class RoleChangeRequestServiceTest {

    @Mock
    private RoleChangeRequestRepository requests;

    @Mock
    private UserRepository users;

    @Mock
    private AuthStateService authStateService;

    @InjectMocks
    private RoleChangeRequestService service;

    @Test
    void submitCreatesRequestForTraveler() {
        UUID userId = UUID.randomUUID();
        User user = user(userId, Role.TRAVELER);
        when(users.findById(userId)).thenReturn(Optional.of(user));
        when(requests.findByTravelerId(userId)).thenReturn(Optional.empty());
        when(requests.save(any(RoleChangeRequest.class))).thenAnswer(invocation -> invocation.getArgument(0));

        var response = service.submit(userId);

        assertThat(response.travelerId()).isEqualTo(userId);
        assertThat(response.status()).isEqualTo(RoleChangeRequest.Status.PENDING);
        verify(requests).save(any(RoleChangeRequest.class));
    }

    @Test
    void submitRejectsNonTraveler() {
        UUID userId = UUID.randomUUID();
        when(users.findById(userId)).thenReturn(Optional.of(user(userId, Role.TRAVEL_MANAGER)));

        assertApiError(() -> service.submit(userId), HttpStatus.CONFLICT);

        verify(requests, never()).findByTravelerId(userId);
    }

    @Test
    void submitRejectsExistingPendingRequest() {
        UUID userId = UUID.randomUUID();
        RoleChangeRequest existing = request(userId, RoleChangeRequest.Status.PENDING);
        when(users.findById(userId)).thenReturn(Optional.of(user(userId, Role.TRAVELER)));
        when(requests.findByTravelerId(userId)).thenReturn(Optional.of(existing));

        assertApiError(() -> service.submit(userId), HttpStatus.CONFLICT);

        verify(requests, never()).save(any(RoleChangeRequest.class));
    }

    @Test
    void submitReplacesPreviouslyReviewedRequest() {
        UUID userId = UUID.randomUUID();
        RoleChangeRequest existing = request(userId, RoleChangeRequest.Status.REJECTED);
        when(users.findById(userId)).thenReturn(Optional.of(user(userId, Role.TRAVELER)));
        when(requests.findByTravelerId(userId)).thenReturn(Optional.of(existing));
        when(requests.save(any(RoleChangeRequest.class))).thenAnswer(invocation -> invocation.getArgument(0));

        var response = service.submit(userId);

        assertThat(response.status()).isEqualTo(RoleChangeRequest.Status.PENDING);
        verify(requests).delete(existing);
        verify(requests).flush();
    }

    @Test
    void getMineReturnsResponseOrNull() {
        UUID userId = UUID.randomUUID();
        RoleChangeRequest existing = request(userId, RoleChangeRequest.Status.PENDING);
        when(requests.findByTravelerId(userId)).thenReturn(Optional.of(existing)).thenReturn(Optional.empty());
        when(users.findById(userId)).thenReturn(Optional.of(user(userId, Role.TRAVELER)));

        assertThat(service.getMine(userId).travelerId()).isEqualTo(userId);
        assertThat(service.getMine(userId)).isNull();
    }

    @Test
    void getMineReturnsRequestWhenTravelerNoLongerExists() {
        UUID userId = UUID.randomUUID();
        RoleChangeRequest existing = request(userId, RoleChangeRequest.Status.PENDING);
        when(requests.findByTravelerId(userId)).thenReturn(Optional.of(existing));
        when(users.findById(userId)).thenReturn(Optional.empty());

        var response = service.getMine(userId);

        assertThat(response.travelerId()).isEqualTo(userId);
        assertThat(response.travelerExists()).isFalse();
        assertThat(response.firstName()).isNull();
        assertThat(response.lastName()).isNull();
        assertThat(response.email()).isNull();
    }

    @Test
    void getAllMapsRequestsToResponses() {
        UUID userId = UUID.randomUUID();
        when(requests.findAllByOrderByCreatedAtDesc())
                .thenReturn(List.of(request(userId, RoleChangeRequest.Status.PENDING)));
        when(users.findById(userId)).thenReturn(Optional.of(user(userId, Role.TRAVELER)));

        var responses = service.getAll();

        assertThat(responses).hasSize(1);
        assertThat(responses.get(0).travelerId()).isEqualTo(userId);
    }

    @Test
    void reviewRejectsMissingRequest() {
        UUID requestId = UUID.randomUUID();
        when(requests.findById(requestId)).thenReturn(Optional.empty());

        assertApiError(() -> service.review(requestId, false), HttpStatus.NOT_FOUND);

        verify(users, never()).findById(any());
    }

    @Test
    void reviewRejectsAlreadyReviewedRequest() {
        UUID userId = UUID.randomUUID();
        UUID requestId = UUID.randomUUID();
        when(requests.findById(requestId))
                .thenReturn(Optional.of(request(userId, RoleChangeRequest.Status.APPROVED)));

        assertApiError(() -> service.review(requestId, false), HttpStatus.CONFLICT);

        verify(users, never()).findById(userId);
    }

    @Test
    void reviewRejectsRequestWhenTravelerIsMissing() {
        UUID userId = UUID.randomUUID();
        UUID requestId = UUID.randomUUID();
        when(requests.findById(requestId))
                .thenReturn(Optional.of(request(userId, RoleChangeRequest.Status.PENDING)));
        when(users.findById(userId)).thenReturn(Optional.empty());

        assertApiError(() -> service.review(requestId, false), HttpStatus.NOT_FOUND);

        verify(requests, never()).save(any(RoleChangeRequest.class));
    }

    @Test
    void reviewCannotApproveRequestWhenTravelerIsMissing() {
        UUID userId = UUID.randomUUID();
        UUID requestId = UUID.randomUUID();
        when(requests.findById(requestId))
                .thenReturn(Optional.of(request(userId, RoleChangeRequest.Status.PENDING)));
        when(users.findById(userId)).thenReturn(Optional.empty());

        assertApiError(() -> service.review(requestId, true), HttpStatus.CONFLICT);

        verify(requests, never()).save(any(RoleChangeRequest.class));
        verify(users, never()).save(any(User.class));
    }

    @Test
    void rejectingPendingRequestDoesNotPromoteTraveler() {
        UUID userId = UUID.randomUUID();
        UUID requestId = UUID.randomUUID();
        User user = user(userId, Role.TRAVELER);
        RoleChangeRequest request = request(userId, RoleChangeRequest.Status.PENDING);
        when(requests.findById(requestId)).thenReturn(Optional.of(request));
        when(users.findById(userId)).thenReturn(Optional.of(user));
        when(requests.save(request)).thenReturn(request);

        var response = service.review(requestId, false);

        assertThat(response.status()).isEqualTo(RoleChangeRequest.Status.REJECTED);
        assertThat(response.reviewedAt()).isNotNull();
        assertThat(user.getRole()).isEqualTo(Role.TRAVELER);
        verify(authStateService, never()).afterCommit(any());
    }

    @Test
    void approvingPendingRequestPromotesTravelerAndMarksRequestReviewed() {
        UUID userId = UUID.randomUUID();
        UUID requestId = UUID.randomUUID();
        User user = new User();
        user.setId(userId);
        user.setFirstName("Ada");
        user.setEmail("ada@example.com");
        user.setRole(Role.TRAVELER);
        user.setTokenVersion(4);

        RoleChangeRequest request = new RoleChangeRequest();
        request.setId(requestId);
        request.setTravelerId(userId);

        when(requests.findById(requestId)).thenReturn(Optional.of(request));
        when(requests.save(any(RoleChangeRequest.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(users.findById(userId)).thenReturn(Optional.of(user));
        when(users.save(user)).thenReturn(user);
        doAnswer(invocation -> {
            ((Runnable) invocation.getArgument(0)).run();
            return null;
        }).when(authStateService).afterCommit(any());

        var response = service.review(requestId, true);

        assertThat(response.status()).isEqualTo(RoleChangeRequest.Status.APPROVED);
        assertThat(response.reviewedAt()).isNotNull();
        assertThat(user.getRole()).isEqualTo(Role.TRAVEL_MANAGER);
        assertThat(user.getTokenVersion()).isEqualTo(5);
        verify(users).save(user);
        verify(authStateService).syncActiveUser(userId, Role.TRAVEL_MANAGER.name(), 5);
    }

    private static User user(UUID id, Role role) {
        User user = new User();
        user.setId(id);
        user.setFirstName("Ada");
        user.setEmail("ada@example.com");
        user.setRole(role);
        return user;
    }

    private static RoleChangeRequest request(UUID userId, RoleChangeRequest.Status status) {
        RoleChangeRequest request = new RoleChangeRequest();
        request.setTravelerId(userId);
        request.setStatus(status);
        return request;
    }

    private static void assertApiError(ThrowingCallable action, HttpStatus expectedStatus) {
        assertThatThrownBy(action)
                .isInstanceOf(ApiException.class)
                .satisfies(exception -> assertThat(((ApiException) exception).getStatus()).isEqualTo(expectedStatus));
    }
}
