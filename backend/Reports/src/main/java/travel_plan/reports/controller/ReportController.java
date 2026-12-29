package travel_plan.reports.controller;

import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import jakarta.validation.Valid;
import travel_plan.reports.dto.Request.CreateReportRequest;
import travel_plan.reports.dto.Response.ManagerReportCountResponse;
import travel_plan.reports.dto.Response.ReportResponse;
import travel_plan.reports.dto.Request.UpdateReportStatusRequest;
import travel_plan.reports.model.enums.ReportStatus;
import travel_plan.reports.service.ReportService;

@RestController
@RequestMapping("/api/reports")
public class ReportController {

        private final ReportService reportService;

        public ReportController(ReportService reportService) {
                this.reportService = reportService;
        }

        // Traveler creates a report
        @PostMapping
        public ResponseEntity<ReportResponse> createReport(
                        @Valid @RequestBody CreateReportRequest request,
                        Authentication authentication) {

                ReportResponse response = reportService.createReport(
                                authentication.getName(),
                                request);

                return ResponseEntity.status(HttpStatus.CREATED).body(response);
        }

        // Traveler retrieves their own reports
        @GetMapping("/my")
        public ResponseEntity<List<ReportResponse>> getMyReports(
                        Authentication authentication) {

                return ResponseEntity.ok(
                                reportService.getMyReports(authentication.getName()));
        }

        // Admin retrieves all reports
        @GetMapping
        public ResponseEntity<List<ReportResponse>> getAllReports(
                        @RequestParam(required = false) ReportStatus status) {

                List<ReportResponse> reports = status == null
                                ? reportService.getAllReports()
                                : reportService.getReportsByStatus(status);

                return ResponseEntity.ok(reports);
        }

        // Admin updates report status
        @PatchMapping("/{reportId}/status")
        public ResponseEntity<ReportResponse> updateReportStatus(
                        @PathVariable UUID reportId,
                        @Valid @RequestBody UpdateReportStatusRequest request,
                        Authentication authentication) {

                return ResponseEntity.ok(
                                reportService.updateReportStatus(
                                                reportId,
                                                authentication.getName(),
                                                request));
        }

        @GetMapping("/manager/count")
        public ResponseEntity<ManagerReportCountResponse> getManagerReportCount(
                        Authentication authentication) {

                return ResponseEntity.ok(
                                reportService.getManagerReportCount(authentication.getName()));
        }
}