package travel_plan.travel.service;

import java.time.LocalDate;
import java.time.ZoneId;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class TravelArchivingScheduler {

    private static final ZoneId TRAVEL_ZONE = ZoneId.of("Africa/Casablanca");

    private final TravelService travelService;

    @Scheduled(cron = "0 0 * * * *", zone = "Africa/Casablanca")
    public void archiveEndedTravels() {
        travelService.archiveEndedTravels(LocalDate.now(TRAVEL_ZONE));
    }
}
