package travel_plan.reports.repository;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import travel_plan.reports.model.Report;
import travel_plan.reports.model.enums.ReportStatus;
import travel_plan.reports.model.enums.ReportTargetType;

@Repository
public interface ReportRepository extends JpaRepository<Report, UUID> {

        // Traveler: retrieve only their own reports
        List<Report> findByReporterIdOrderByCreatedAtDesc(String reporterId);

        // Admin: retrieve all reports, newest first
        List<Report> findAllByOrderByCreatedAtDesc();

        // Filter reports by status
        List<Report> findByStatusOrderByCreatedAtDesc(ReportStatus status);

        // Filter reports by target
        List<Report> findByTargetTypeAndTargetIdOrderByCreatedAtDesc(
                        ReportTargetType targetType,
                        String targetId);

        // Count reports for a specific target
        long countByTargetTypeAndTargetId(
                        ReportTargetType targetType,
                        String targetId);

        // Count reports by status
        long countByStatus(ReportStatus status);

        long countByTargetTypeAndTargetIdIn(
                        ReportTargetType targetType,
                        List<String> targetIds);
}