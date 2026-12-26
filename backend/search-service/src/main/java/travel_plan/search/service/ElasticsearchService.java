package travel_plan.search.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.elasticsearch.client.elc.NativeQuery;
import org.springframework.data.elasticsearch.core.ElasticsearchOperations;
import org.springframework.data.elasticsearch.core.SearchHit;
import org.springframework.data.elasticsearch.core.SearchHits;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import co.elastic.clients.elasticsearch._types.FieldValue;
import co.elastic.clients.elasticsearch._types.query_dsl.BoolQuery;
import co.elastic.clients.elasticsearch._types.query_dsl.Query;
import lombok.extern.slf4j.Slf4j;
import travel_plan.search.client.TravelSummaryClient;
import travel_plan.search.document.TravelDocument;
import travel_plan.search.dto.response.PageResponse;
import travel_plan.search.dto.response.TravelSummaryDto;
import travel_plan.search.dto.response.TravelSuggestionDto;
import travel_plan.search.model.enums.TravelStatus;
import travel_plan.search.model.enums.TransportType;
import travel_plan.search.repository.TravelDocumentRepository;

@Service
@Slf4j
@Transactional(readOnly = true)
public class ElasticsearchService {

    private static final int SUGGESTION_LIMIT = 10;

    private final ElasticsearchOperations elasticsearchOperations;
    private final TravelDocumentRepository travelDocumentRepository;
    private final TravelSummaryClient travelSummaryClient;

    public ElasticsearchService(
            ElasticsearchOperations elasticsearchOperations,
            TravelDocumentRepository travelDocumentRepository,
            TravelSummaryClient travelSummaryClient) {
        this.elasticsearchOperations = elasticsearchOperations;
        this.travelDocumentRepository = travelDocumentRepository;
        this.travelSummaryClient = travelSummaryClient;
    }

    public PageResponse<TravelSummaryDto> search(
            String text, TravelStatus status, LocalDate startDate, LocalDate endDate,
            TransportType transportType, int page, int size) {
        return search(text, status, startDate, endDate, transportType, null, null, null, "date", page, size);
    }

    public PageResponse<TravelSummaryDto> search(
            String text,
            TravelStatus status,
            LocalDate startDate,
            LocalDate endDate,
            TransportType transportType,
            BigDecimal minPrice,
            BigDecimal maxPrice,
            List<UUID> travelIds,
            String sort,
            int page,
            int size) {
        return search(text, status, startDate, endDate, transportType, page, size, null);
    }

    public PageResponse<TravelSummaryDto> search(
            String text,
            TravelStatus status,
            LocalDate startDate,
            LocalDate endDate,
            TransportType transportType,
            int page,
            int size,
            String createdBy) {
        if (page < 0 || size < 1 || size > 100) {
            throw new IllegalArgumentException("Invalid page or size parameters");
        }
        if (startDate != null && endDate != null && startDate.isAfter(endDate)) {
            throw new IllegalArgumentException("Start date cannot be after end date");
        }
        if ((minPrice != null && minPrice.signum() < 0) || (maxPrice != null && maxPrice.signum() < 0)
                || (minPrice != null && maxPrice != null && minPrice.compareTo(maxPrice) > 0)) {
            throw new IllegalArgumentException("Invalid price range");
        }
        if (!List.of("date", "price-asc", "price-desc").contains(sort)) {
            throw new IllegalArgumentException("Invalid sort option");
        }
        if (createdBy != null) {
            return searchPostgres(text, status, startDate, endDate, transportType, page, size, createdBy);
        }

        BoolQuery.Builder bool = new BoolQuery.Builder();
        if (travelIds != null && !travelIds.isEmpty()) {
            List<String> idStrings = travelIds.stream()
                    .map(UUID::toString)
                    .toList();
            bool.filter(query -> query.ids(ids -> ids.values(idStrings)));
        }
        if (text != null && !text.isBlank()) {
            String normalizedText = text.trim();
            String transportTypePattern = "*" + escapeWildcard(normalizedText) + "*";
            bool.must(query -> query.bool(textQuery -> textQuery
                    .should(clause -> clause.multiMatch(match -> match
                            .query(normalizedText)
                            .fields(
                                    "title^3",
                                    "description",
                                    "destinationCities",
                                    "destinationCountries",
                                    "transportOrigins",
                                    "transportDestinations",
                                    "activityNames",
                                    "activityDescriptions",
                                    "accommodationNames",
                                    "accommodationAddresses")))
                    .should(clause -> clause.wildcard(wildcard -> wildcard
                            .field("transportTypes")
                            .value(transportTypePattern)
                            .caseInsensitive(true)))
                    .minimumShouldMatch("1")));
        }
        if (status != null) {
            bool.filter(query -> query.term(term -> term
                    .field("status")
                    .value(FieldValue.of(status.name()))));
        }
        if (startDate != null) {
            bool.filter(query -> query.range(range -> range.date(date -> date
                    .field("endDate")
                    .gte(startDate.toString()))));
        }
        if (endDate != null) {
            bool.filter(query -> query.range(range -> range.date(date -> date
                    .field("startDate")
                    .lte(endDate.toString()))));
        }
        if (transportType != null) {
            bool.filter(query -> query.term(term -> term
                    .field("transportTypes")
                    .value(FieldValue.of(transportType.name()))));
        }
        if (minPrice != null || maxPrice != null) {
            bool.filter(query -> query.range(range -> {
                var price = range.number(number -> {
                    number.field("finalPrice");
                    if (minPrice != null) number.gte(minPrice.doubleValue());
                    if (maxPrice != null) number.lte(maxPrice.doubleValue());
                    return number;
                });
                return price;
            }));
        }

        NativeQuery query = NativeQuery.builder()
                .withQuery(Query.of(builder -> builder.bool(bool.build())))
                .withPageable(PageRequest.of(page, size, elasticsearchSort(sort)))
                .build();
        SearchHits<TravelDocument> hits;
        try {
            hits = elasticsearchOperations.search(query, TravelDocument.class);
        } catch (RuntimeException exception) {
            log.warn("Elasticsearch travel search failed; using PostgreSQL search as a fallback", exception);
            return searchPostgres(text, status, startDate, endDate, transportType, page, size, createdBy);
            log.warn("Elasticsearch travel search failed", exception);
            throw new IllegalStateException("Elasticsearch search unavailable", exception);
        }
        List<UUID> ids = hits.getSearchHits().stream()
                .map(SearchHit::getContent)
                .map(TravelDocument::getId)
                .filter(Objects::nonNull)
                .toList();

        List<TravelSummaryDto> content = travelSummaryClient.getTravelSummariesByIds(ids);
        long total = hits.getTotalHits();
        int totalPages = total == 0 ? 0 : (int) ((total + size - 1) / size);
        return new PageResponse<>(content, page, size, total, totalPages);
    }

    public List<TravelSuggestionDto> suggest(String queryText) {
        if (queryText == null || queryText.isBlank() || queryText.trim().length() < 2) return List.of();
        String term = queryText.trim();
        try {
            Query query = Query.of(q -> q.bool(b -> b.should(s -> s.match(m -> m.field("title").query(term).fuzziness("AUTO")))
                    .should(s -> s.match(m -> m.field("destinationCities").query(term).fuzziness("AUTO")))
                    .should(s -> s.match(m -> m.field("destinationCountries").query(term).fuzziness("AUTO")))
                    .minimumShouldMatch("1")));
            SearchHits<TravelDocument> hits = elasticsearchOperations.search(
                    NativeQuery.builder().withQuery(query).withMaxResults(100).build(), TravelDocument.class);
            List<TravelSuggestionDto> suggestions = new java.util.ArrayList<>();
            java.util.Set<String> seen = new java.util.HashSet<>();
            for (SearchHit<TravelDocument> hit : hits.getSearchHits()) {
                TravelDocument doc = hit.getContent();
                addSuggestion(suggestions, seen, new TravelSuggestionDto(doc.getId(), doc.getTitle(), TravelSuggestionDto.Type.TRAVEL));
                if (suggestions.size() >= SUGGESTION_LIMIT) break;
                List<String> cities = doc.getDestinationCities() == null ? List.of() : doc.getDestinationCities();
                List<String> countries = doc.getDestinationCountries() == null ? List.of() : doc.getDestinationCountries();
                List<UUID> destinationIds = doc.getDestinationIds() == null ? List.of() : doc.getDestinationIds();
                for (int i = 0; i < Math.min(cities.size(), countries.size()); i++) {
                    UUID destinationId = i < destinationIds.size() ? destinationIds.get(i) : null;
                    addSuggestion(suggestions, seen, new TravelSuggestionDto(destinationId, cities.get(i) + ", " + countries.get(i), TravelSuggestionDto.Type.DESTINATION));
                    if (suggestions.size() >= SUGGESTION_LIMIT) break;
                }
                if (suggestions.size() >= SUGGESTION_LIMIT) break;
            }
            return suggestions;
        } catch (RuntimeException exception) {
            log.warn("Elasticsearch travel suggestions failed", exception);
            throw new IllegalStateException("Elasticsearch suggestions unavailable", exception);
        }
    }

    @Transactional
    public void index(TravelDocument document) {
        if (document == null) {
            return;
        }
        travelDocumentRepository.save(document);
    }

    @Transactional
    public void indexById(UUID travelId) {
        // Indexing by ID is handled by the IndexingEventConsumer which receives the full document
        // from travel-service. This method is available for direct programmatic use.
    }

    @Transactional
    public void delete(UUID travelId) {
        travelDocumentRepository.deleteById(travelId);
    }

    private void addSuggestion(List<TravelSuggestionDto> result, java.util.Set<String> seen, TravelSuggestionDto item) {
        if (item.id() != null && item.title() != null && seen.add(item.type() + ":" + item.title().toLowerCase(java.util.Locale.ROOT))) result.add(item);
    }

    private Sort elasticsearchSort(String sort) {
        if (sort.equals("price-asc")) {
            return Sort.by(Sort.Order.asc("finalPrice"), Sort.Order.asc("startDate"),
                    Sort.Order.desc("createdAt"));
        }
        if (sort.equals("price-desc")) {
            return Sort.by(Sort.Order.desc("finalPrice"), Sort.Order.asc("startDate"),
                    Sort.Order.desc("createdAt"));
        }
        return Sort.by(Sort.Order.asc("startDate"), Sort.Order.desc("createdAt"));
    }

    private static String escapeWildcard(String text) {
        return text.replace("\\", "\\\\")
                .replace("*", "\\*")
                .replace("?", "\\?");
    }
}
