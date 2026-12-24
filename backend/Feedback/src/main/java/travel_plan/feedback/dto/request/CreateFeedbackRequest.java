
package travel_plan.feedback.dto.request;

import java.util.UUID;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CreateFeedbackRequest(

        @NotNull(message = "Subscription ID is required") UUID subscriptionId,

        @Min(value = 1, message = "Rating must be at least 1") @Max(value = 5, message = "Rating must not exceed 5") int rating,

        @Size(max = 2000, message = "Comment cannot exceed 2000 characters")
        @NotBlank(message = "Comment is required") String comment

) {
}
