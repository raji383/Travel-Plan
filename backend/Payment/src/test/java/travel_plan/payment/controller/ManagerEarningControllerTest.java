package travel_plan.payment.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.http.HttpStatus;

import travel_plan.payment.exception.ApiException;
import travel_plan.payment.model.ManagerEarning;
import travel_plan.payment.model.ManagerPayout;
import travel_plan.payment.model.enums.EarningStatus;
import travel_plan.payment.repository.ManagerEarningRepository;
import travel_plan.payment.repository.ManagerPayoutRepository;
import travel_plan.payment.service.PayoutService;

@ExtendWith(MockitoExtension.class)
class ManagerEarningControllerTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 26);

    @Mock
    private ManagerEarningRepository earningRepository;
    @Mock
    private ManagerPayoutRepository payoutRepository;
    @Mock
    private PayoutService payoutService;

    private ManagerEarningController controller;

    @BeforeEach
    void setUp() {
        controller = new ManagerEarningController(earningRepository, payoutRepository, payoutService,
                Clock.fixed(Instant.parse("2026-12-26T12:00:00Z"), ZoneOffset.UTC));
    }

    @Test
    void groupsEarningsByStatusAndTravelEndDate() {
        ManagerEarning available = earning(EarningStatus.PENDING, "USD", "10.00", TODAY.minusDays(1));
        ManagerEarning pending = earning(EarningStatus.PENDING, "USD", "5.00", TODAY);
        ManagerEarning processing = earning(EarningStatus.PROCESSING, "EUR", "8.00", null);
        ManagerEarning paid = earning(EarningStatus.PAID, "USD", "3.00", null);
        ManagerEarning reversed = mock(ManagerEarning.class);
        when(reversed.getStatus()).thenReturn(EarningStatus.REVERSED);
        List<ManagerEarning> earnings = List.of(available, pending, processing, paid, reversed);
        List<ManagerPayout> payouts = List.of();
        when(earningRepository.findByManagerIdOrderByCreatedAtDesc("manager-1")).thenReturn(earnings);
        when(payoutRepository.findByManagerIdOrderByCreatedAtDesc("manager-1")).thenReturn(payouts);

        var totals = controller.myEarnings("manager-1", "travel_manager");

        assertThat(totals.available()).containsEntry("USD", new BigDecimal("10.00"));
        assertThat(totals.pending()).containsEntry("USD", new BigDecimal("5.00"));
        assertThat(totals.processing()).containsEntry("EUR", new BigDecimal("8.00"));
        assertThat(totals.paid()).containsEntry("USD", new BigDecimal("3.00"));
        assertThat(totals.earnings()).isSameAs(earnings);
        assertThat(totals.payouts()).isSameAs(payouts);

        when(earningRepository.findByManagerIdOrderByCreatedAtDesc("admin-1")).thenReturn(List.of());
        when(payoutRepository.findByManagerIdOrderByCreatedAtDesc("admin-1")).thenReturn(List.of());
        assertThat(controller.myEarnings("admin-1", "ADMIN").earnings()).isEmpty();
    }

    @Test
    void rejectsMissingIdentityAndNonManagerRoles() {
        assertThatThrownBy(() -> controller.myEarnings(" ", "TRAVEL_MANAGER"))
                .isInstanceOf(ApiException.class)
                .satisfies(error -> assertThat(((ApiException) error).getStatus())
                        .isEqualTo(HttpStatus.UNAUTHORIZED));
        assertThatThrownBy(() -> controller.myEarnings("manager-1", "TRAVELER"))
                .isInstanceOf(ApiException.class)
                .satisfies(error -> assertThat(((ApiException) error).getStatus())
                        .isEqualTo(HttpStatus.FORBIDDEN));
    }

    @Test
    void onlyAdminsCanTriggerPayoutProcessing() {
        assertThatThrownBy(() -> controller.triggerPayouts("TRAVEL_MANAGER"))
                .isInstanceOf(ApiException.class)
                .satisfies(error -> assertThat(((ApiException) error).getStatus())
                        .isEqualTo(HttpStatus.FORBIDDEN));

        controller.triggerPayouts("admin");

        verify(payoutService).runPayouts();
        verify(payoutService).reconcilePayouts();
    }

    private static ManagerEarning earning(EarningStatus status, String currency, String amount,
            LocalDate travelEndDate) {
        ManagerEarning earning = mock(ManagerEarning.class);
        when(earning.getStatus()).thenReturn(status);
        when(earning.getCurrency()).thenReturn(currency);
        when(earning.getNetAmount()).thenReturn(new BigDecimal(amount));
        if (status == EarningStatus.PENDING) {
            when(earning.getTravelEndDate()).thenReturn(travelEndDate);
        }
        return earning;
    }
}