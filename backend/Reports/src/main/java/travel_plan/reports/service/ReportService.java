package travel_plan.reports.service;

import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jakarta.persistence.EntityNotFoundException;
import travel_plan.reports.dto.Request.CreateReportRequest;
import travel_plan.reports.dto.Request.UpdateReportStatusRequest;
import travel_plan.reports.dto.Response.ReportResponse;
import travel_plan.reports.model.Report;
import travel_plan.reports.model.enums.ReportStatus;
import travel_plan.reports.repository.ReportRepository;

@Service
@Transactional
public class ReportService {

    private final ReportRepository reportRepository;

    public ReportService(ReportRepository reportRepository) {
        this.reportRepository = reportRepository;
    }

    // Traveler creates a report
    public ReportResponse createReport(
            String reporterId,
            CreateReportRequest request) {

        Report report = new Report();
        report.setReporterId(reporterId);
        report.setTargetType(request.targetType());
        report.setTargetId(request.targetId());
        report.setDescription(request.description());
        report.setStatus(ReportStatus.PENDING);

        return ReportResponse.from(reportRepository.save(report));
    }

    // Traveler retrieves only their own reports
    @Transactional(readOnly = true)
    public List<ReportResponse> getMyReports(String reporterId) {
        return reportRepository.findByReporterIdOrderByCreatedAtDesc(reporterId)
                .stream()
                .map(ReportResponse::from)
                .toList();
    }

    // Admin retrieves all reports
    @Transactional(readOnly = true)
    public List<ReportResponse> getAllReports() {
        return reportRepository.findAllByOrderByCreatedAtDesc()
                .stream()
                .map(ReportResponse::from)
                .toList();
    }

    // Admin retrieves reports by status
    @Transactional(readOnly = true)
    public List<ReportResponse> getReportsByStatus(ReportStatus status) {
        return reportRepository.findByStatusOrderByCreatedAtDesc(status)
                .stream()
                .map(ReportResponse::from)
                .toList();
    }

    // Admin updates report status and review note
    public ReportResponse updateReportStatus(
            UUID reportId,
            String adminId,
            UpdateReportStatusRequest request) {

        Report report = reportRepository.findById(reportId)
                .orElseThrow(() ->
                        new EntityNotFoundException("Report not found: " + reportId));

        report.setStatus(request.status());
        report.setAdminNote(request.adminNote());
        report.setReviewedBy(adminId);

        return ReportResponse.from(reportRepository.save(report));
    }

    // Count reports for a specific target
    @Transactional(readOnly = true)
    public long countReportsForTarget(
            travel_plan.reports.model.enums.ReportTargetType targetType,
            String targetId) {

        return reportRepository.countByTargetTypeAndTargetId(targetType, targetId);
    }
}