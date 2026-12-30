package travel_plan.reports.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import jakarta.persistence.EntityNotFoundException;
import travel_plan.reports.dto.Request.CreateReportRequest;
import travel_plan.reports.dto.Request.UpdateReportStatusRequest;
import travel_plan.reports.dto.Response.ReportResponse;
import travel_plan.reports.model.Report;
import travel_plan.reports.model.enums.ReportStatus;
import travel_plan.reports.model.enums.ReportTargetType;
import travel_plan.reports.repository.ReportRepository;

@ExtendWith(MockitoExtension.class)
class ReportServiceTest {

    @Mock
    private ReportRepository reportRepository;

    @InjectMocks
    private ReportService reportService;

    @Test
    void createReportSetsPendingStatusAndPersistsFields() {
        UUID id = UUID.randomUUID();
        Instant now = Instant.parse("2026-01-01T10:00:00Z");
        when(reportRepository.save(any(Report.class))).thenAnswer(invocation -> {
            Report report = invocation.getArgument(0);
            report.setId(id);
            report.setCreatedAt(now);
            report.setUpdatedAt(now);
            return report;
        });
        CreateReportRequest request = new CreateReportRequest(
                ReportTargetType.TRAVEL, "travel-1", "Description");

        ReportResponse response = reportService.createReport("traveler-1", request);

        ArgumentCaptor<Report> captor = ArgumentCaptor.forClass(Report.class);
        verify(reportRepository).save(captor.capture());
        Report saved = captor.getValue();
        assertThat(saved.getReporterId()).isEqualTo("traveler-1");
        assertThat(saved.getTargetType()).isEqualTo(ReportTargetType.TRAVEL);
        assertThat(saved.getTargetId()).isEqualTo("travel-1");
        assertThat(saved.getDescription()).isEqualTo("Description");
        assertThat(saved.getStatus()).isEqualTo(ReportStatus.PENDING);
        assertThat(response.id()).isEqualTo(id);
        assertThat(response.reporterId()).isEqualTo("traveler-1");
        assertThat(response.targetType()).isEqualTo(ReportTargetType.TRAVEL);
        assertThat(response.targetId()).isEqualTo("travel-1");
        assertThat(response.description()).isEqualTo("Description");
        assertThat(response.status()).isEqualTo(ReportStatus.PENDING);
        assertThat(response.createdAt()).isEqualTo(now);
        assertThat(response.updatedAt()).isEqualTo(now);
    }

    @Test
    void getMyReportsReturnsMappedReports() {
        Report first = report(UUID.randomUUID(), "traveler-1", ReportStatus.PENDING);
        Report second = report(UUID.randomUUID(), "traveler-1", ReportStatus.RESOLVED);
        when(reportRepository.findByReporterIdOrderByCreatedAtDesc("traveler-1"))
                .thenReturn(List.of(first, second));

        List<ReportResponse> result = reportService.getMyReports("traveler-1");

        assertThat(result).extracting(ReportResponse::id)
                .containsExactly(first.getId(), second.getId());
        verify(reportRepository).findByReporterIdOrderByCreatedAtDesc("traveler-1");
    }

    @Test
    void getAllReportsReturnsMappedReports() {
        Report first = report(UUID.randomUUID(), "traveler-1", ReportStatus.PENDING);
        when(reportRepository.findAllByOrderByCreatedAtDesc()).thenReturn(List.of(first));

        List<ReportResponse> result = reportService.getAllReports();

        assertThat(result).hasSize(1);
        assertThat(result.get(0).id()).isEqualTo(first.getId());
        verify(reportRepository).findAllByOrderByCreatedAtDesc();
    }

    @Test
    void getReportsByStatusReturnsMappedReports() {
        Report first = report(UUID.randomUUID(), "traveler-1", ReportStatus.REJECTED);
        when(reportRepository.findByStatusOrderByCreatedAtDesc(ReportStatus.REJECTED))
                .thenReturn(List.of(first));

        List<ReportResponse> result = reportService.getReportsByStatus(ReportStatus.REJECTED);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).status()).isEqualTo(ReportStatus.REJECTED);
        verify(reportRepository).findByStatusOrderByCreatedAtDesc(ReportStatus.REJECTED);
    }

    @Test
    void updateReportStatusUpdatesFieldsAndReturnsResponse() {
        UUID reportId = UUID.randomUUID();
        Report existing = report(reportId, "traveler-1", ReportStatus.PENDING);
        when(reportRepository.findById(reportId)).thenReturn(Optional.of(existing));
        when(reportRepository.save(existing)).thenReturn(existing);

        ReportResponse response = reportService.updateReportStatus(
                reportId,
                "admin-1",
                new UpdateReportStatusRequest(ReportStatus.REVIEWED, "Checked"));

        assertThat(existing.getStatus()).isEqualTo(ReportStatus.REVIEWED);
        assertThat(existing.getAdminNote()).isEqualTo("Checked");
        assertThat(existing.getReviewedBy()).isEqualTo("admin-1");
        assertThat(response.status()).isEqualTo(ReportStatus.REVIEWED);
        assertThat(response.adminNote()).isEqualTo("Checked");
        assertThat(response.reviewedBy()).isEqualTo("admin-1");
        verify(reportRepository).save(existing);
    }

    @Test
    void updateReportStatusThrowsWhenReportMissing() {
        UUID reportId = UUID.randomUUID();
        when(reportRepository.findById(reportId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> reportService.updateReportStatus(
                reportId,
                "admin-1",
                new UpdateReportStatusRequest(ReportStatus.RESOLVED, "Done")))
                .isInstanceOf(EntityNotFoundException.class)
                .hasMessage("Report not found: " + reportId);
    }

    @Test
    void countReportsForTargetDelegatesToRepository() {
        when(reportRepository.countByTargetTypeAndTargetId(ReportTargetType.MANAGER, "manager-1"))
                .thenReturn(3L);

        long count = reportService.countReportsForTarget(ReportTargetType.MANAGER, "manager-1");

        assertThat(count).isEqualTo(3L);
        verify(reportRepository).countByTargetTypeAndTargetId(ReportTargetType.MANAGER, "manager-1");
    }

    private static Report report(UUID id, String reporterId, ReportStatus status) {
        Report report = new Report();
        report.setId(id);
        report.setReporterId(reporterId);
        report.setTargetType(ReportTargetType.TRAVEL);
        report.setTargetId("travel-1");
        report.setDescription("Description");
        report.setStatus(status);
        report.setAdminNote("note");
        report.setReviewedBy("admin-1");
        report.setCreatedAt(Instant.parse("2026-01-01T10:00:00Z"));
        report.setUpdatedAt(Instant.parse("2026-01-02T10:00:00Z"));
        return report;
    }
}
