package travel_plan.reports.dto.Response;

import java.time.Instant;
import java.util.UUID;

import travel_plan.reports.model.Report;
import travel_plan.reports.model.enums.ReportStatus;
import travel_plan.reports.model.enums.ReportTargetType;

public record ReportResponse(
        UUID id,
        String reporterId,
        ReportTargetType targetType,
        String targetId,
        String description,
        ReportStatus status,
        String adminNote,
        String reviewedBy,
        Instant createdAt,
        Instant updatedAt
) {

    public static ReportResponse from(Report report) {
        return new ReportResponse(
                report.getId(),
                report.getReporterId(),
                report.getTargetType(),
                report.getTargetId(),
                report.getDescription(),
                report.getStatus(),
                report.getAdminNote(),
                report.getReviewedBy(),
                report.getCreatedAt(),
                report.getUpdatedAt()
        );
    }
}