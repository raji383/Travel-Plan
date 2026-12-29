package travel_plan.reports.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import travel_plan.reports.dto.Request.CreateReportRequest;
import travel_plan.reports.dto.Request.UpdateReportStatusRequest;
import travel_plan.reports.dto.Response.ReportResponse;
import travel_plan.reports.model.enums.ReportStatus;
import travel_plan.reports.model.enums.ReportTargetType;
import travel_plan.reports.security.GatewayHeaderAuthFilter;
import travel_plan.reports.security.SecurityConfig;
import travel_plan.reports.service.ReportService;

@WebMvcTest(ReportController.class)
@Import({SecurityConfig.class, GatewayHeaderAuthFilter.class})
@TestPropertySource(properties = "reports.gateway-secret=test-gateway-secret")
class ReportControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private ReportService reportService;

    @Test
    void requiresAuthentication() throws Exception {
        mockMvc.perform(get("/api/reports"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"))
                .andExpect(jsonPath("$.message").value("Authentication required"));
    }

    @Test
    void allowsHealthEndpointWithoutAuthentication() throws Exception {
        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isNotFound());
    }

    @Test
    void createsReport() throws Exception {
        UUID id = UUID.randomUUID();
        ReportResponse response = response(id, ReportStatus.PENDING);
        when(reportService.createReport(eq("traveler-1"), any(CreateReportRequest.class)))
                .thenReturn(response);

        mockMvc.perform(post("/api/reports")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"targetType":"TRAVEL","targetId":"travel-1","description":"Description"}
                                """)
                        .header("X-Authenticated-User-Id", "traveler-1")
                        .header("X-Authenticated-Role", "TRAVELER")
                        .header("X-Internal-Gateway-Secret", "test-gateway-secret"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(id.toString()))
                .andExpect(jsonPath("$.reporterId").value("traveler-1"))
                .andExpect(jsonPath("$.status").value("PENDING"));

        verify(reportService).createReport(eq("traveler-1"), eq(new CreateReportRequest(
                ReportTargetType.TRAVEL, "travel-1", "Description")));
    }

    @Test
    void rejectsInvalidCreateRequest() throws Exception {
        mockMvc.perform(post("/api/reports")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"targetType":null,"targetId":"","description":""}
                                """)
                        .header("X-Authenticated-User-Id", "traveler-1")
                        .header("X-Authenticated-Role", "TRAVELER")
                        .header("X-Internal-Gateway-Secret", "test-gateway-secret"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void returnsCurrentUserReports() throws Exception {
        UUID id = UUID.randomUUID();
        when(reportService.getMyReports("traveler-1"))
                .thenReturn(List.of(response(id, ReportStatus.PENDING)));

        mockMvc.perform(get("/api/reports/my")
                        .header("X-Authenticated-User-Id", "traveler-1")
                        .header("X-Authenticated-Role", "TRAVELER")
                        .header("X-Internal-Gateway-Secret", "test-gateway-secret"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(id.toString()));
    }

    @Test
    void returnsAllReportsWhenNoStatusFilter() throws Exception {
        UUID id = UUID.randomUUID();
        when(reportService.getAllReports())
                .thenReturn(List.of(response(id, ReportStatus.PENDING)));

        mockMvc.perform(get("/api/reports")
                        .header("X-Authenticated-User-Id", "admin-1")
                        .header("X-Authenticated-Role", "ADMIN")
                        .header("X-Internal-Gateway-Secret", "test-gateway-secret"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].status").value("PENDING"));
    }

    @Test
    void filtersReportsByStatus() throws Exception {
        UUID id = UUID.randomUUID();
        when(reportService.getReportsByStatus(ReportStatus.RESOLVED))
                .thenReturn(List.of(response(id, ReportStatus.RESOLVED)));

        mockMvc.perform(get("/api/reports")
                        .param("status", "RESOLVED")
                        .header("X-Authenticated-User-Id", "admin-1")
                        .header("X-Authenticated-Role", "ADMIN")
                        .header("X-Internal-Gateway-Secret", "test-gateway-secret"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].status").value("RESOLVED"));
    }

    @Test
    void rejectsUnknownStatusFilter() throws Exception {
        mockMvc.perform(get("/api/reports")
                        .param("status", "UNKNOWN")
                        .header("X-Authenticated-User-Id", "admin-1")
                        .header("X-Authenticated-Role", "ADMIN")
                        .header("X-Internal-Gateway-Secret", "test-gateway-secret"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void updatesReportStatus() throws Exception {
        UUID id = UUID.randomUUID();
        ReportResponse response = new ReportResponse(
                id,
                "traveler-1",
                ReportTargetType.TRAVEL,
                "travel-1",
                "Description",
                ReportStatus.RESOLVED,
                "Fixed",
                "admin-1",
                Instant.parse("2026-01-01T10:00:00Z"),
                Instant.parse("2026-01-02T10:00:00Z"));
        when(reportService.updateReportStatus(
                eq(id),
                eq("admin-1"),
                eq(new UpdateReportStatusRequest(ReportStatus.RESOLVED, "Fixed"))))
                .thenReturn(response);

        mockMvc.perform(patch("/api/reports/{reportId}/status", id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status":"RESOLVED","adminNote":"Fixed"}
                                """)
                        .header("X-Authenticated-User-Id", "admin-1")
                        .header("X-Authenticated-Role", "ADMIN")
                        .header("X-Internal-Gateway-Secret", "test-gateway-secret"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("RESOLVED"))
                .andExpect(jsonPath("$.adminNote").value("Fixed"))
                .andExpect(jsonPath("$.reviewedBy").value("admin-1"));
    }

    @Test
    void rejectsInvalidUpdateRequest() throws Exception {
        UUID id = UUID.randomUUID();

        mockMvc.perform(patch("/api/reports/{reportId}/status", id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status":null,"adminNote":"note"}
                                """)
                        .header("X-Authenticated-User-Id", "admin-1")
                        .header("X-Authenticated-Role", "ADMIN")
                        .header("X-Internal-Gateway-Secret", "test-gateway-secret"))
                .andExpect(status().isBadRequest());
    }

    private static ReportResponse response(UUID id, ReportStatus status) {
        return new ReportResponse(
                id,
                "traveler-1",
                ReportTargetType.TRAVEL,
                "travel-1",
                "Description",
                status,
                null,
                null,
                Instant.parse("2026-01-01T10:00:00Z"),
                Instant.parse("2026-01-01T10:00:00Z"));
    }
}
