package travel_plan.feedback.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import travel_plan.feedback.dto.request.CreateFeedbackRequest;
import travel_plan.feedback.dto.response.FeedbackResponse;
import travel_plan.feedback.service.FeedbackService;

@ExtendWith(MockitoExtension.class)
class FeedbackControllerTest {

    private static final UUID TRAVEL_ID = UUID.randomUUID();
    private static final UUID SUBSCRIPTION_ID = UUID.randomUUID();
    private static final UUID FEEDBACK_ID = UUID.randomUUID();
    private static final String USER_ID = "traveler-123";

    @Mock private FeedbackService feedbackService;
    @InjectMocks private FeedbackController controller;

    @Test
    void createReturnsCreated() {
        var auth = new UsernamePasswordAuthenticationToken(USER_ID, "",
                List.of(new SimpleGrantedAuthority("ROLE_TRAVELER")));
        var request = new CreateFeedbackRequest(SUBSCRIPTION_ID, 5, "Great trip");
        var response = new FeedbackResponse(FEEDBACK_ID, TRAVEL_ID, SUBSCRIPTION_ID, USER_ID,
                5, "Great trip", null, null);

        when(feedbackService.create(TRAVEL_ID, request, auth)).thenReturn(response);

        var result = controller.create(TRAVEL_ID, request, auth);

        assertThat(result.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(result.getBody()).isEqualTo(response);
    }

    @Test
    void getMyFeedbackReturnsOk() {
        var auth = new UsernamePasswordAuthenticationToken(USER_ID, "",
                List.of(new SimpleGrantedAuthority("ROLE_TRAVELER")));
        var response = List.<FeedbackResponse>of();
        when(feedbackService.getMyFeedback(auth)).thenReturn(response);

        var result = controller.getMyFeedback(auth);

        assertThat(result.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(result.getBody()).isEqualTo(response);
    }

    @Test
    void getTravelFeedbackReturnsOk() {
        var auth = new UsernamePasswordAuthenticationToken(USER_ID, "",
                List.of(new SimpleGrantedAuthority("ROLE_TRAVELER")));
        var response = List.<FeedbackResponse>of();
        when(feedbackService.getTravelFeedback(TRAVEL_ID, auth)).thenReturn(response);

        var result = controller.getTravelFeedback(TRAVEL_ID, auth);

        assertThat(result.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(result.getBody()).isEqualTo(response);
    }

    @Test
    void getManagerFeedbackReturnsOk() {
        var auth = new UsernamePasswordAuthenticationToken("manager-1", "",
                List.of(new SimpleGrantedAuthority("ROLE_TRAVEL_MANAGER")));
        var response = List.<FeedbackResponse>of();
        when(feedbackService.getManagerFeedback(auth)).thenReturn(response);

        var result = controller.getManagerFeedback(auth);

        assertThat(result.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(result.getBody()).isEqualTo(response);
    }

    @Test
    void getAdminFeedbackReturnsOk() {
        var auth = new UsernamePasswordAuthenticationToken("admin-1", "",
                List.of(new SimpleGrantedAuthority("ROLE_ADMIN")));
        var response = List.<FeedbackResponse>of();
        when(feedbackService.getAdminFeedback(auth)).thenReturn(response);

        var result = controller.getAdminFeedback(auth);

        assertThat(result.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(result.getBody()).isEqualTo(response);
    }

    @Test
    void deleteFeedbackReturnsNoContent() {
        var auth = new UsernamePasswordAuthenticationToken("admin-1", "",
                List.of(new SimpleGrantedAuthority("ROLE_ADMIN")));

        var result = controller.deleteFeedback(FEEDBACK_ID, auth);

        assertThat(result.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        verify(feedbackService).deleteFeedback(FEEDBACK_ID, auth);
    }
}
