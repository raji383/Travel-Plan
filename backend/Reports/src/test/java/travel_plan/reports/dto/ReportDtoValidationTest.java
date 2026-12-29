package travel_plan.reports.dto;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Set;

import org.junit.jupiter.api.Test;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import travel_plan.reports.dto.Request.CreateReportRequest;
import travel_plan.reports.dto.Request.UpdateReportStatusRequest;
import travel_plan.reports.model.enums.ReportStatus;
import travel_plan.reports.model.enums.ReportTargetType;

class ReportDtoValidationTest {

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    @Test
    void validReportRequestsPassValidation() {
        assertThat(validator.validate(new CreateReportRequest(
                ReportTargetType.TRAVEL, "travel-1", "Description"))).isEmpty();
        assertThat(validator.validate(new UpdateReportStatusRequest(
                ReportStatus.RESOLVED, "Note"))).isEmpty();
        assertThat(validator.validate(new UpdateReportStatusRequest(
                ReportStatus.REVIEWED, null))).isEmpty();
    }

    @Test
    void createReportRequestRejectsMissingAndBlankFields() {
        CreateReportRequest request = new CreateReportRequest(null, " ", "");

        Set<ConstraintViolation<CreateReportRequest>> violations = validator.validate(request);

        assertThat(violations)
                .extracting(violation -> violation.getPropertyPath().toString())
                .containsExactlyInAnyOrder("targetType", "targetId", "description");
    }

    @Test
    void updateReportStatusRequestRejectsMissingStatus() {
        UpdateReportStatusRequest request = new UpdateReportStatusRequest(null, "Note");

        Set<ConstraintViolation<UpdateReportStatusRequest>> violations = validator.validate(request);

        assertThat(violations)
                .extracting(violation -> violation.getPropertyPath().toString())
                .containsExactly("status");
    }

    @Test
    void recordsImplementValueEqualityAndStringRepresentation() {
        CreateReportRequest create = new CreateReportRequest(
                ReportTargetType.MANAGER, "manager-1", "Description");
        CreateReportRequest sameCreate = new CreateReportRequest(
                ReportTargetType.MANAGER, "manager-1", "Description");
        UpdateReportStatusRequest update = new UpdateReportStatusRequest(
                ReportStatus.REJECTED, "Reason");
        UpdateReportStatusRequest sameUpdate = new UpdateReportStatusRequest(
                ReportStatus.REJECTED, "Reason");

        assertThat(create).isEqualTo(sameCreate);
        assertThat(create.hashCode()).isEqualTo(sameCreate.hashCode());
        assertThat(create.toString()).contains("manager-1");
        assertThat(update).isEqualTo(sameUpdate);
        assertThat(update.hashCode()).isEqualTo(sameUpdate.hashCode());
        assertThat(update.toString()).contains("REJECTED");
    }
}
