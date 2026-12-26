
package travel_plan.feedback.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import travel_plan.feedback.dto.request.CreateFeedbackRequest;
import travel_plan.feedback.dto.response.FeedbackResponse;
import travel_plan.feedback.service.FeedbackService;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/feedback")
@RequiredArgsConstructor
public class FeedbackController {

    private final FeedbackService feedbackService;

    @PostMapping("/travels/{travelId}")
    public ResponseEntity<FeedbackResponse> create(
            @PathVariable UUID travelId,
            @Valid @RequestBody CreateFeedbackRequest request,
            Authentication authentication) {
        FeedbackResponse response = feedbackService.create(
                travelId,
                request,
                authentication);

        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("/me")
    public ResponseEntity<List<FeedbackResponse>> getMyFeedback(
            Authentication authentication) {
        return ResponseEntity.ok(
                feedbackService.getMyFeedback(authentication));
    }

    @GetMapping("/travels/{travelId}")
    public ResponseEntity<List<FeedbackResponse>> getTravelFeedback(
            @PathVariable UUID travelId,
            Authentication authentication) {
        return ResponseEntity.ok(
                feedbackService.getTravelFeedback(travelId, authentication));
    }

    @GetMapping("/manager")
    public ResponseEntity<List<FeedbackResponse>> getManagerFeedback(
            Authentication authentication) {
        return ResponseEntity.ok(
                feedbackService.getManagerFeedback(authentication));
    }

    @GetMapping("/admin")
    public ResponseEntity<List<FeedbackResponse>> getAdminFeedback(
            Authentication authentication) {
        return ResponseEntity.ok(
                feedbackService.getAdminFeedback(authentication));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteFeedback(
            @PathVariable UUID id,
            Authentication authentication) {
        feedbackService.deleteFeedback(id, authentication);
        return ResponseEntity.noContent().build();
    }
}
