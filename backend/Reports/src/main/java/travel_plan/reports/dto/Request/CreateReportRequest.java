package travel_plan.reports.dto.Request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import travel_plan.reports.model.enums.ReportTargetType;

public record CreateReportRequest(

        @NotNull
        ReportTargetType targetType,

        @NotBlank
        @Size(max = 255)
        String targetId,

        @NotBlank
        @Size(max = 5000)
        String description

) {}