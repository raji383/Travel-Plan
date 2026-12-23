package travel_plan.travel.search;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import travel_plan.travel.search.event.TravelDeletedEvent;
import travel_plan.travel.search.event.TravelIndexingEvent;
import travel_plan.travel.search.model.TravelIndexOutboxEntry;
import travel_plan.travel.repository.TravelDocumentRepository;
import travel_plan.travel.search.repository.TravelIndexOutboxRepository;

@SpringBootTest(properties = { "INTERNAL_TOKEN=test-internal-token", "travel.payment-release-outbox.enabled=false" })
class TravelIndexingOutboxIntegrationTest {

    @Autowired
    private ApplicationEventPublisher eventPublisher;
    @Autowired
    private TravelIndexOutboxRepository outboxRepository;
    @Autowired
    private PlatformTransactionManager transactionManager;

    @MockitoBean
    private TravelDocumentRepository travelDocumentRepository;

    @BeforeEach
    void clearOutbox() {
        outboxRepository.deleteAll();
    }

    @Test
    void recordsIndexAndDeleteRequestsOnlyWhenTheTravelTransactionCommits() {
        UUID indexedTravelId = UUID.randomUUID();
        UUID deletedTravelId = UUID.randomUUID();
        TransactionTemplate transaction = new TransactionTemplate(transactionManager);

        transaction.executeWithoutResult(status -> {
            eventPublisher.publishEvent(new TravelIndexingEvent(indexedTravelId));
            eventPublisher.publishEvent(new TravelDeletedEvent(deletedTravelId));
        });

        assertThat(outboxRepository.findAll())
                .extracting(TravelIndexOutboxEntry::getTravelId)
                .containsExactlyInAnyOrder(indexedTravelId, deletedTravelId);
        assertThat(outboxRepository.findAll())
                .extracting(TravelIndexOutboxEntry::getOperation)
                .containsExactlyInAnyOrder(
                        TravelIndexOutboxEntry.Operation.INDEX,
                        TravelIndexOutboxEntry.Operation.DELETE);
    }

    @Test
    void discardsIndexRequestsWhenThePostgresTransactionRollsBack() {
        TransactionTemplate transaction = new TransactionTemplate(transactionManager);
        UUID travelId = UUID.randomUUID();

        transaction.executeWithoutResult(status -> {
            eventPublisher.publishEvent(new TravelIndexingEvent(travelId));
            status.setRollbackOnly();
        });

        assertThat(outboxRepository.findAll()).isEmpty();
    }
}
