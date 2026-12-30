package travel_plan.reports.dto.Request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import travel_plan.reports.model.enums.ReportStatus;

public record UpdateReportStatusRequest(

        @NotNull
        ReportStatus status,

        @Size(max = 5000)
        String adminNote

) {}