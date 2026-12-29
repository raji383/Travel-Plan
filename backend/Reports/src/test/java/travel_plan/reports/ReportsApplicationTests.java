package travel_plan.reports;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import travel_plan.reports.model.Report;
import travel_plan.reports.model.enums.ReportStatus;
import travel_plan.reports.model.enums.ReportTargetType;
import travel_plan.reports.repository.ReportRepository;

@SpringBootTest
class ReportsApplicationTests {

    @Autowired
    private ReportRepository reportRepository;

    @Test
    void contextLoads() {
        assertThat(reportRepository).isNotNull();
    }

    @Test
    void persistsReportWithGeneratedIdAndTimestamps() {
        Report report = new Report();
        report.setReporterId("traveler-1");
        report.setTargetType(ReportTargetType.MANAGER);
        report.setTargetId("manager-1");
        report.setDescription("Unfair treatment");
        report.setStatus(ReportStatus.PENDING);

        Report saved = reportRepository.saveAndFlush(report);

        assertThat(saved.getId()).isNotNull();
        assertThat(saved.getCreatedAt()).isNotNull();
        assertThat(saved.getUpdatedAt()).isNotNull();
        assertThat(reportRepository.findById(saved.getId())).isPresent();
        assertThat(reportRepository.findByReporterIdOrderByCreatedAtDesc("traveler-1"))
                .extracting(Report::getId)
                .contains(saved.getId());
        assertThat(reportRepository.findAllByOrderByCreatedAtDesc())
                .extracting(Report::getId)
                .contains(saved.getId());
        assertThat(reportRepository.findByStatusOrderByCreatedAtDesc(ReportStatus.PENDING))
                .extracting(Report::getId)
                .contains(saved.getId());
        assertThat(reportRepository.findByTargetTypeAndTargetIdOrderByCreatedAtDesc(
                ReportTargetType.MANAGER, "manager-1"))
                .extracting(Report::getId)
                .contains(saved.getId());
        assertThat(reportRepository.countByTargetTypeAndTargetId(
                ReportTargetType.MANAGER, "manager-1")).isGreaterThanOrEqualTo(1);
        assertThat(reportRepository.countByStatus(ReportStatus.PENDING)).isGreaterThanOrEqualTo(1);
    }
}
