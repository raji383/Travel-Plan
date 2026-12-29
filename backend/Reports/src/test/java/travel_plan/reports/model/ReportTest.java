package travel_plan.reports.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import travel_plan.reports.dto.Response.ReportResponse;
import travel_plan.reports.model.enums.ReportStatus;
import travel_plan.reports.model.enums.ReportTargetType;

class ReportTest {

    @Test
    void onCreateDefaultsNullStatusToPending() {
        Report report = new Report();
        report.setStatus(null);

        report.onCreate();

        assertThat(report.getStatus()).isEqualTo(ReportStatus.PENDING);
    }

    @Test
    void onCreateKeepsExistingStatus() {
        Report report = new Report();
        report.setStatus(ReportStatus.RESOLVED);

        report.onCreate();

        assertThat(report.getStatus()).isEqualTo(ReportStatus.RESOLVED);
    }

    @Test
    void gettersSettersAndResponseMappingPreserveValues() {
        UUID id = UUID.randomUUID();
        Instant created = Instant.parse("2026-01-01T10:00:00Z");
        Instant updated = Instant.parse("2026-01-02T10:00:00Z");
        Report report = new Report();
        report.setId(id);
        report.setReporterId("traveler-1");
        report.setTargetType(ReportTargetType.MANAGER);
        report.setTargetId("manager-1");
        report.setDescription("Description");
        report.setStatus(ReportStatus.REVIEWED);
        report.setAdminNote("Note");
        report.setReviewedBy("admin-1");
        report.setCreatedAt(created);
        report.setUpdatedAt(updated);

        ReportResponse response = ReportResponse.from(report);

        assertThat(report.getId()).isEqualTo(id);
        assertThat(report.getReporterId()).isEqualTo("traveler-1");
        assertThat(report.getTargetType()).isEqualTo(ReportTargetType.MANAGER);
        assertThat(report.getTargetId()).isEqualTo("manager-1");
        assertThat(report.getDescription()).isEqualTo("Description");
        assertThat(report.getStatus()).isEqualTo(ReportStatus.REVIEWED);
        assertThat(report.getAdminNote()).isEqualTo("Note");
        assertThat(report.getReviewedBy()).isEqualTo("admin-1");
        assertThat(report.getCreatedAt()).isEqualTo(created);
        assertThat(report.getUpdatedAt()).isEqualTo(updated);
        assertThat(response.id()).isEqualTo(id);
        assertThat(response.reporterId()).isEqualTo("traveler-1");
        assertThat(response.targetType()).isEqualTo(ReportTargetType.MANAGER);
        assertThat(response.targetId()).isEqualTo("manager-1");
        assertThat(response.description()).isEqualTo("Description");
        assertThat(response.status()).isEqualTo(ReportStatus.REVIEWED);
        assertThat(response.adminNote()).isEqualTo("Note");
        assertThat(response.reviewedBy()).isEqualTo("admin-1");
        assertThat(response.createdAt()).isEqualTo(created);
        assertThat(response.updatedAt()).isEqualTo(updated);
        assertThat(response).isEqualTo(ReportResponse.from(report));
        assertThat(response.hashCode()).isEqualTo(ReportResponse.from(report).hashCode());
        assertThat(response.toString()).contains("traveler-1");
    }

    @Test
    void enumsExposeAllExpectedValues() {
        assertThat(ReportStatus.values()).containsExactly(
                ReportStatus.PENDING,
                ReportStatus.REVIEWED,
                ReportStatus.RESOLVED,
                ReportStatus.REJECTED);
        assertThat(ReportStatus.valueOf("PENDING")).isEqualTo(ReportStatus.PENDING);
        assertThat(ReportTargetType.values()).containsExactly(
                ReportTargetType.MANAGER,
                ReportTargetType.TRAVEL);
        assertThat(ReportTargetType.valueOf("TRAVEL")).isEqualTo(ReportTargetType.TRAVEL);
    }
}
