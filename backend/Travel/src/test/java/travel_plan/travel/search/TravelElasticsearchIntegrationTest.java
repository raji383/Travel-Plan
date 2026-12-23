package travel_plan.travel.search;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.elasticsearch.core.ElasticsearchOperations;
import org.springframework.data.elasticsearch.core.IndexOperations;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

import travel_plan.travel.model.Accommodation;
import travel_plan.travel.model.Activity;
import travel_plan.travel.model.Destination;
import travel_plan.travel.model.Travel;
import travel_plan.travel.model.Transportation;
import travel_plan.travel.model.enums.TransportType;
import travel_plan.travel.model.enums.TravelStatus;
import travel_plan.travel.repository.TravelDocumentRepository;
import travel_plan.travel.repository.TravelRepository;
import travel_plan.travel.search.document.TravelDocument;
import travel_plan.travel.search.event.TravelDeletedEvent;
import travel_plan.travel.search.event.TravelIndexingEvent;
import travel_plan.travel.search.model.TravelIndexOutboxEntry;
import travel_plan.travel.search.repository.TravelIndexOutboxRepository;
import travel_plan.travel.search.repository.TravelIndexStateRepository;
import travel_plan.travel.search.service.TravelDocumentLoader;
import travel_plan.travel.search.service.TravelIndexInitializer;
import travel_plan.travel.search.service.TravelIndexOutboxClaimService;
import travel_plan.travel.search.service.TravelIndexOutboxService;
import travel_plan.travel.search.service.TravelIndexingService;
import travel_plan.travel.search.service.TravelSearchService;

@Testcontainers
@SpringBootTest(properties = {
        "INTERNAL_TOKEN=test-internal-token",
        "travel.payment-release-outbox.enabled=false",
        "travel.elasticsearch.index-initialization.enabled=false",
        "travel.elasticsearch.outbox.enabled=false"
})
class TravelElasticsearchIntegrationTest {

    @Container
    private static final GenericContainer<?> ELASTICSEARCH = new GenericContainer<>(
            DockerImageName.parse("docker.elastic.co/elasticsearch/elasticsearch:8.17.4"))
                    .withExposedPorts(9200)
                    .withEnv("discovery.type", "single-node")
                    .withEnv("xpack.security.enabled", "false")
                    .withEnv("ES_JAVA_OPTS", "-Xms512m -Xmx512m")
                    .waitingFor(Wait.forHttp("/_cluster/health")
                            .forPort(9200)
                            .forStatusCode(HttpStatus.OK.value()));

    @Container
    private static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:17-alpine");

    @DynamicPropertySource
    static void serviceProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.elasticsearch.uris",
                () -> "http://" + ELASTICSEARCH.getHost() + ":" + ELASTICSEARCH.getMappedPort(9200));
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.driver-class-name", () -> "org.postgresql.Driver");
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
        registry.add("travel.elasticsearch.outbox.poll-delay", () -> "3600000");
    }

    @Autowired
    private ElasticsearchOperations elasticsearchOperations;
    @Autowired
    private TravelDocumentRepository documentRepository;
    @Autowired
    private TravelRepository travelRepository;
    @Autowired
    private TravelIndexInitializer indexInitializer;
    @Autowired
    private TravelIndexingService indexingService;
    @Autowired
    private TravelDocumentLoader documentLoader;
    @Autowired
    private TravelSearchService searchService;
    @Autowired
    private TravelIndexOutboxService outboxService;
    @Autowired
    private TravelIndexOutboxClaimService claimService;
    @Autowired
    private TravelIndexOutboxRepository outboxRepository;
    @Autowired
    private TravelIndexStateRepository indexStateRepository;
    @Autowired
    private ApplicationEventPublisher eventPublisher;
    @Autowired
    private JdbcTemplate jdbcTemplate;
    @Autowired
    private PlatformTransactionManager transactionManager;

    @BeforeEach
    void cleanIndexAndDatabase() {
        indexInitializer.ensureIndex();
        documentRepository.deleteAll();
        travelRepository.deleteAll();
        outboxRepository.deleteAll();
        indexStateRepository.deleteAll();
        elasticsearchOperations.indexOps(TravelDocument.class).refresh();
    }

    @Test
    void initializesIndexAndMappingIdempotently() {
        indexInitializer.ensureIndex();
        indexInitializer.ensureIndex();

        IndexOperations index = elasticsearchOperations.indexOps(TravelDocument.class);
        assertThat(index.exists()).isTrue();
        var properties = (java.util.Map<?, ?>) index.getMapping().get("properties");
        assertFieldType(properties, "title", "text");
        assertFieldType(properties, "status", "keyword");
        assertFieldType(properties, "startDate", "date");
        assertFieldType(properties, "basePrice", "scaled_float");
        assertFieldType(properties, "transportTypes", "keyword");
        assertFieldType(properties, "destinationCities", "text");
    }

    @Test
    void createsUpdatesReadsAndDeletesDocumentsInElasticsearch() {
        UUID id = UUID.randomUUID();
        TravelDocument document = document(id, "First title", "Description", TravelStatus.PUBLISHED,
                LocalDate.of(2026, 8, 1), LocalDate.of(2026, 8, 10), Instant.parse("2026-07-01T00:00:00Z"));
        documentRepository.save(document);
        refreshIndex();
        assertThat(documentRepository.findById(id)).get().extracting(TravelDocument::getTitle)
                .isEqualTo("First title");

        document.setTitle("Updated title");
        documentRepository.save(document);
        refreshIndex();
        assertThat(documentRepository.findById(id)).get().extracting(TravelDocument::getTitle)
                .isEqualTo("Updated title");

        documentRepository.deleteById(id);
        refreshIndex();
        assertThat(documentRepository.findById(id)).isEmpty();
    }

    @Test
    void indexesTravelAggregateAndSearchesNestedFieldsAndFilters() {
        Travel travel = aggregateTravel("Atlas adventure");
        Travel saved = travelRepository.saveAndFlush(travel);

        assertThat(documentLoader.load(saved.getId())).isPresent();
        indexingService.index(saved.getId());
        refreshIndex();

        TravelDocument indexed = documentRepository.findById(saved.getId()).orElseThrow();
        assertThat(indexed.getDestinationCities()).contains("RabatSearchToken");
        assertThat(indexed.getActivityNames()).contains("MuseumSearchToken");
        assertThat(indexed.getAccommodationAddresses()).contains("HotelAddressSearchToken");

        assertThat(searchService.search("RabatSearchToken", null, null, null, null, 0, 10)
                .content()).extracting(summary -> summary.id()).containsExactly(saved.getId());
        assertThat(searchService.search("MuseumSearchToken", null, null, null, null, 0, 10)
                .content()).extracting(summary -> summary.id()).containsExactly(saved.getId());
        assertThat(searchService.search("HotelAddressSearchToken", null, null, null, null, 0, 10)
                .content()).extracting(summary -> summary.id()).containsExactly(saved.getId());
        assertThat(searchService.search(null, TravelStatus.PUBLISHED,
                LocalDate.of(2026, 8, 5), LocalDate.of(2026, 8, 12),
                TransportType.FLIGHT, 0, 10).content())
                .extracting(summary -> summary.id()).containsExactly(saved.getId());
    }

    @Test
    void autocompleteUsesAutoFuzzinessForCityCountryAndTravelTitles() {
        UUID travelId = UUID.randomUUID();
        UUID destinationId = UUID.randomUUID();
        TravelDocument document = document(travelId, "Casablanca Escape", "", TravelStatus.PUBLISHED,
                LocalDate.of(2026, 8, 1), LocalDate.of(2026, 8, 5), Instant.now());
        document.setDestinationIds(List.of(destinationId));
        document.setDestinationCities(List.of("Rabat"));
        document.setDestinationCountries(List.of("Morocco"));
        documentRepository.save(document);
        refreshIndex();

        assertThat(searchService.suggest("Rabbat"))
                .contains(new travel_plan.travel.dto.response.TravelSuggestionDto(
                        destinationId, "Rabat, Morocco", travel_plan.travel.dto.response.TravelSuggestionDto.Type.DESTINATION));
        assertThat(searchService.suggest("Casablanka"))
                .contains(new travel_plan.travel.dto.response.TravelSuggestionDto(
                        travelId, "Casablanca Escape", travel_plan.travel.dto.response.TravelSuggestionDto.Type.TRAVEL));
        assertThat(searchService.suggest("Casablanca Escape"))
                .contains(new travel_plan.travel.dto.response.TravelSuggestionDto(
                        travelId, "Casablanca Escape", travel_plan.travel.dto.response.TravelSuggestionDto.Type.TRAVEL));
        assertThat(searchService.suggest("Rabat"))
                .contains(new travel_plan.travel.dto.response.TravelSuggestionDto(
                        destinationId, "Rabat, Morocco", travel_plan.travel.dto.response.TravelSuggestionDto.Type.DESTINATION));
        assertThat(searchService.suggest("Rabbatzzz")).isEmpty();
        assertThat(searchService.suggest("x")).isEmpty();
    }

    @Test
    void searchUsesCreatedAtSortingAndPagination() {
        Travel first = travelRepository.saveAndFlush(basicTravel("First", TravelStatus.PUBLISHED));
        Travel second = travelRepository.saveAndFlush(basicTravel("Second", TravelStatus.PUBLISHED));
        documentRepository.save(document(first.getId(), "First", "Common search phrase", TravelStatus.PUBLISHED,
                LocalDate.of(2026, 8, 1), LocalDate.of(2026, 8, 10), Instant.parse("2026-07-01T00:00:00Z")));
        documentRepository.save(document(second.getId(), "Second", "Common search phrase", TravelStatus.PUBLISHED,
                LocalDate.of(2026, 8, 1), LocalDate.of(2026, 8, 10), Instant.parse("2026-07-02T00:00:00Z")));
        refreshIndex();

        var page = searchService.search("Common search phrase", TravelStatus.PUBLISHED,
                null, null, null, 0, 1);
        assertThat(page.totalElements()).isEqualTo(2);
        assertThat(page.totalPages()).isEqualTo(2);
        assertThat(page.content()).extracting(summary -> summary.id()).containsExactly(second.getId());
    }

    @Test
    void outboxIndexesAndDeletesDocumentsAfterTheDatabaseTransactionCommits() {
        Travel saved = travelRepository.saveAndFlush(aggregateTravel("Outbox trip"));
        TransactionTemplate transaction = new TransactionTemplate(transactionManager);
        transaction.executeWithoutResult(status -> eventPublisher.publishEvent(new TravelIndexingEvent(saved.getId())));

        var claimed = claimService.claimPending();
        assertThat(claimed).hasSize(1);
        var operation = claimed.get(0);
        assertThat(operation.operation()).isEqualTo(TravelIndexOutboxEntry.Operation.INDEX);
        indexingService.index(operation.travelId());
        assertThat(claimService.complete(operation)).isTrue();
        refreshIndex();
        assertThat(documentRepository.findById(saved.getId())).isPresent();

        travelRepository.deleteById(saved.getId());
        transaction.executeWithoutResult(status -> eventPublisher.publishEvent(new TravelDeletedEvent(saved.getId())));
        var deleteClaim = claimService.claimPending().get(0);
        assertThat(deleteClaim.operation()).isEqualTo(TravelIndexOutboxEntry.Operation.DELETE);
        indexingService.delete(deleteClaim.travelId());
        assertThat(claimService.complete(deleteClaim)).isTrue();
        refreshIndex();
        assertThat(documentRepository.findById(saved.getId())).isEmpty();
    }

    @Test
    void concurrentReplicasClaimOnlyOneOperationForATravelAndExpiredClaimsRecover() throws Exception {
        UUID travelId = UUID.randomUUID();
        outboxRepository.saveAllAndFlush(List.of(
                TravelIndexOutboxEntry.index(travelId),
                TravelIndexOutboxEntry.delete(travelId)));

        CountDownLatch start = new CountDownLatch(1);
        ExecutorService replicas = Executors.newFixedThreadPool(2);
        try {
            Future<List<TravelIndexOutboxClaimService.ClaimedOperation>> first = replicas.submit(() -> {
                start.await();
                return claimService.claimPending();
            });
            Future<List<TravelIndexOutboxClaimService.ClaimedOperation>> second = replicas.submit(() -> {
                start.await();
                return claimService.claimPending();
            });
            start.countDown();
            List<TravelIndexOutboxClaimService.ClaimedOperation> claimed =
                    java.util.stream.Stream.concat(first.get().stream(), second.get().stream()).toList();

            assertThat(claimed).hasSize(1);
            var firstClaim = claimed.get(0);
            jdbcTemplate.update(
                    "update travel_index_outbox set lease_until = ? where id = ?",
                    OffsetDateTime.ofInstant(Instant.now().minusSeconds(1), ZoneOffset.UTC),
                    firstClaim.id());
            var recovered = claimService.claimPending();
            assertThat(recovered).hasSize(1);
            assertThat(recovered.get(0).id()).isEqualTo(firstClaim.id());
            assertThat(recovered.get(0).claimToken()).isNotEqualTo(firstClaim.claimToken());
        } finally {
            replicas.shutdownNow();
        }
    }

    @Test
    void startupReindexEnqueuesEachExistingTravelOnceAcrossReplicas() {
        travelRepository.saveAllAndFlush(List.of(
                basicTravel("Reindex one", TravelStatus.PUBLISHED),
                basicTravel("Reindex two", TravelStatus.DRAFT)));

        outboxService.enqueueInitialReindexIfNeeded();
        outboxService.enqueueInitialReindexIfNeeded();

        assertThat(outboxRepository.findAll()).hasSize(2);
    }

    private void refreshIndex() {
        elasticsearchOperations.indexOps(TravelDocument.class).refresh();
    }

    private static void assertFieldType(java.util.Map<?, ?> properties, String name, String expectedType) {
        Object mapping = properties.get(name);
        assertThat(mapping).isInstanceOf(java.util.Map.class);
        assertThat(((java.util.Map<?, ?>) mapping).get("type")).isEqualTo(expectedType);
    }

    private Travel aggregateTravel(String title) {
        Travel travel = basicTravel(title, TravelStatus.PUBLISHED);
        Destination destination = new Destination();
        destination.setCity("RabatSearchToken");
        destination.setCountry("MoroccoSearchToken");
        destination.setPosition(0);
        destination.setArrivalDate(LocalDate.of(2026, 8, 3));
        destination.setDepartureDate(LocalDate.of(2026, 8, 9));
        travel.addDestination(destination);

        Activity activity = new Activity();
        activity.setName("MuseumSearchToken");
        activity.setDescription("HistorySearchToken");
        activity.setActivityDate(LocalDate.of(2026, 8, 5));
        activity.setPrice(BigDecimal.TEN);
        destination.addActivity(activity);

        Accommodation accommodation = new Accommodation();
        accommodation.setName("RiadSearchToken");
        accommodation.setAddress("HotelAddressSearchToken");
        accommodation.setCheckIn(LocalDate.of(2026, 8, 3));
        accommodation.setCheckOut(LocalDate.of(2026, 8, 9));
        accommodation.setPrice(BigDecimal.TEN);
        destination.addAccommodation(accommodation);

        Transportation transportation = new Transportation();
        transportation.setType(TransportType.FLIGHT);
        transportation.setOrigin("OriginSearchToken");
        transportation.setDestination("AirportSearchToken");
        transportation.setPrice(BigDecimal.TEN);
        travel.addTransportation(transportation);
        return travel;
    }

    private Travel basicTravel(String title, TravelStatus status) {
        Travel travel = new Travel();
        travel.setTitle(title);
        travel.setDescription("Travel description");
        travel.setStartDate(LocalDate.of(2026, 8, 1));
        travel.setEndDate(LocalDate.of(2026, 8, 15));
        travel.setBasePrice(BigDecimal.valueOf(100));
        travel.setDiscountPercent(BigDecimal.ZERO);
        travel.setStatus(status);
        return travel;
    }

    private TravelDocument document(
            UUID id,
            String title,
            String description,
            TravelStatus status,
            LocalDate startDate,
            LocalDate endDate,
            Instant createdAt) {
        TravelDocument document = new TravelDocument();
        document.setId(id);
        document.setTitle(title);
        document.setDescription(description);
        document.setStatus(status.name());
        document.setStartDate(startDate);
        document.setEndDate(endDate);
        document.setBasePrice(BigDecimal.valueOf(100));
        document.setDiscountPercent(BigDecimal.ZERO);
        document.setFinalPrice(BigDecimal.valueOf(100));
        document.setCurrency("MAD");
        document.setCreatedAt(createdAt);
        document.setDestinationCities(List.of("RabatSearchToken"));
        document.setDestinationCountries(List.of("MoroccoSearchToken"));
        document.setTransportTypes(List.of(TransportType.FLIGHT.name()));
        document.setTransportOrigins(List.of("OriginSearchToken"));
        document.setTransportDestinations(List.of("AirportSearchToken"));
        document.setActivityNames(List.of("MuseumSearchToken"));
        document.setActivityDescriptions(List.of("HistorySearchToken"));
        document.setAccommodationNames(List.of("RiadSearchToken"));
        document.setAccommodationAddresses(List.of("HotelAddressSearchToken"));
        return document;
    }
}
