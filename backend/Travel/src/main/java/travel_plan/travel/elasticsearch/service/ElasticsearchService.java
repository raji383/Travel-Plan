package travel_plan.travel.elasticsearch.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.elasticsearch.client.elc.NativeQuery;
import org.springframework.data.elasticsearch.core.ElasticsearchOperations;
import org.springframework.data.elasticsearch.core.SearchHit;
import org.springframework.data.elasticsearch.core.SearchHits;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import co.elastic.clients.elasticsearch._types.FieldValue;
import co.elastic.clients.elasticsearch._types.query_dsl.BoolQuery;
import co.elastic.clients.elasticsearch._types.query_dsl.Query;
import lombok.extern.slf4j.Slf4j;
import travel_plan.travel.dto.response.PageResponse;
import travel_plan.travel.dto.response.TravelSummaryDto;
import travel_plan.travel.dto.response.TravelSuggestionDto;
import travel_plan.travel.exceptions.ApiException;
import travel_plan.travel.model.Travel;
import travel_plan.travel.model.enums.TravelStatus;
import travel_plan.travel.model.enums.TransportType;
import travel_plan.travel.repository.DestinationRepository;
import travel_plan.travel.repository.MediaRepository;
import travel_plan.travel.repository.TravelRepository;
import travel_plan.travel.search.document.TravelDocument;
import travel_plan.travel.search.repository.TravelDocumentRepository;
import travel_plan.travel.search.service.TravelDocumentLoader;
import travel_plan.travel.specification.TravelSpecification;

@Service
@Slf4j
@Transactional(readOnly = true)
public class ElasticsearchService {

    private static final int SUGGESTION_LIMIT = 10;

    private final ElasticsearchOperations elasticsearchOperations;
    private final TravelRepository travelRepository;
    private final DestinationRepository destinationRepository;
    private final MediaRepository mediaRepository;
    private final TravelDocumentRepository travelDocumentRepository;
    private final TravelDocumentLoader travelDocumentLoader;

    public ElasticsearchService(
            ElasticsearchOperations elasticsearchOperations,
            TravelRepository travelRepository,
            DestinationRepository destinationRepository,
            MediaRepository mediaRepository,
            TravelDocumentRepository travelDocumentRepository,
            TravelDocumentLoader travelDocumentLoader) {
        this.elasticsearchOperations = elasticsearchOperations;
        this.travelRepository = travelRepository;
        this.destinationRepository = destinationRepository;
        this.mediaRepository = mediaRepository;
        this.travelDocumentRepository = travelDocumentRepository;
        this.travelDocumentLoader = travelDocumentLoader;
    }

    public PageResponse<TravelSummaryDto> search(
            String text, TravelStatus status, LocalDate startDate, LocalDate endDate,
            TransportType transportType, int page, int size) {
        return search(text, status, startDate, endDate, transportType, null, null, "date", page, size);
    }

    public PageResponse<TravelSummaryDto> search(
            String text,
            TravelStatus status,
            LocalDate startDate,
            LocalDate endDate,
            TransportType transportType,
            BigDecimal minPrice,
            BigDecimal maxPrice,
            String sort,
            int page,
            int size) {
        if (page < 0 || size < 1 || size > 100) {
            throw ApiException.badRequest("Invalid page or size parameters");
        }
        if (startDate != null && endDate != null && startDate.isAfter(endDate)) {
            throw ApiException.badRequest("Start date cannot be after end date");
        }
        if ((minPrice != null && minPrice.signum() < 0) || (maxPrice != null && maxPrice.signum() < 0)
                || (minPrice != null && maxPrice != null && minPrice.compareTo(maxPrice) > 0)) {
            throw ApiException.badRequest("Invalid price range");
        }
        if (!List.of("date", "price-asc", "price-desc").contains(sort)) {
            throw ApiException.badRequest("Invalid sort option");
        }

        BoolQuery.Builder bool = new BoolQuery.Builder();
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
            return searchPostgres(text, status, startDate, endDate, transportType, minPrice, maxPrice, sort, page, size);
        }
        List<UUID> ids = hits.getSearchHits().stream()
                .map(SearchHit::getContent)
                .map(TravelDocument::getId)
                .filter(Objects::nonNull)
                .toList();

        List<TravelSummaryDto> content = ids.isEmpty()
                ? List.of()
                : loadSummariesInSearchOrder(ids);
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
            log.warn("Elasticsearch travel suggestions failed; using PostgreSQL fallback");
            return suggestPostgres(term);
        }
    }

    @Transactional
    public void index(UUID travelId) {
        travelDocumentLoader.load(travelId)
                .ifPresentOrElse(
                        travelDocumentRepository::save,
                        () -> travelDocumentRepository.deleteById(travelId));
    }

    @Transactional
    public void delete(UUID travelId) {
        travelDocumentRepository.deleteById(travelId);
    }

    private List<TravelSuggestionDto> suggestPostgres(String term) {
        List<TravelSuggestionDto> result = new java.util.ArrayList<>();
        java.util.Set<String> seen = new java.util.HashSet<>();
        travelRepository.findTitleSuggestions(term, PageRequest.of(0, SUGGESTION_LIMIT))
                .forEach(t -> addSuggestion(result, seen, new TravelSuggestionDto(t.getId(), t.getTitle(), TravelSuggestionDto.Type.TRAVEL)));
        destinationRepository.findSuggestions(term, PageRequest.of(0, SUGGESTION_LIMIT)).forEach(d -> {
            String name = d.getCity() + ", " + d.getCountry();
            addSuggestion(result, seen, new TravelSuggestionDto(d.getId(), name, TravelSuggestionDto.Type.DESTINATION));
        });
        return result.stream().limit(SUGGESTION_LIMIT).toList();
    }

    private static void addSuggestion(List<TravelSuggestionDto> result, java.util.Set<String> seen, TravelSuggestionDto item) {
        if (item.id() != null && item.title() != null && seen.add(item.type() + ":" + item.title().toLowerCase(java.util.Locale.ROOT))) result.add(item);
    }

    private PageResponse<TravelSummaryDto> searchPostgres(
            String text,
            TravelStatus status,
            LocalDate startDate,
            LocalDate endDate,
            TransportType transportType,
            BigDecimal minPrice,
            BigDecimal maxPrice,
            String sort,
            int page,
            int size) {
        Specification<Travel> specification = (root, query, builder) -> builder.conjunction();
        if (text != null && !text.isBlank()) {
            specification = specification.and(TravelSpecification.hasKeyword(text.trim()));
        }
        if (status != null) {
            specification = specification.and(TravelSpecification.hasStatus(status));
        }
        if (startDate != null) {
            specification = specification.and(TravelSpecification.startsAfterOrOn(startDate));
        }
        if (endDate != null) {
            specification = specification.and(TravelSpecification.endsBeforeOrOn(endDate));
        }
        if (transportType != null) {
            specification = specification.and(TravelSpecification.hasTransportType(transportType));
        }
        if (minPrice != null) specification = specification.and(TravelSpecification.finalPriceAtLeast(minPrice));
        if (maxPrice != null) specification = specification.and(TravelSpecification.finalPriceAtMost(maxPrice));

        Page<Travel> travelPage = travelRepository.findAll(
                specification,
                PageRequest.of(page, size, databaseSort(sort)));
        List<UUID> ids = travelPage.getContent().stream().map(Travel::getId).toList();
        List<TravelSummaryDto> content = mapSummariesInSearchOrder(ids, travelPage.getContent());
        return new PageResponse<>(
                content,
                travelPage.getNumber(),
                travelPage.getSize(),
                travelPage.getTotalElements(),
                travelPage.getTotalPages());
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

    private Sort databaseSort(String sort) {
        if (sort.equals("price-asc")) {
            return Sort.by(Sort.Order.asc("finalPriceForSort"), Sort.Order.asc("startDate"),
                    Sort.Order.desc("createdAt"), Sort.Order.asc("id"));
        }
        if (sort.equals("price-desc")) {
            return Sort.by(Sort.Order.desc("finalPriceForSort"), Sort.Order.asc("startDate"),
                    Sort.Order.desc("createdAt"), Sort.Order.asc("id"));
        }
        return Sort.by(Sort.Order.asc("startDate"), Sort.Order.desc("createdAt"), Sort.Order.asc("id"));
    }

    private List<TravelSummaryDto> loadSummariesInSearchOrder(List<UUID> ids) {
        List<Travel> travels = travelRepository.findAllById(ids);
        return mapSummariesInSearchOrder(ids, travels);
    }

    private List<TravelSummaryDto> mapSummariesInSearchOrder(List<UUID> ids, List<Travel> sourceTravels) {
        if (ids.isEmpty()) {
            return List.of();
        }

        Map<UUID, Travel> travels = sourceTravels.stream()
                .collect(Collectors.toMap(Travel::getId, Function.identity()));
        Map<UUID, Long> destinationCounts = destinationRepository.countByTravelIds(ids).stream()
                .collect(Collectors.toMap(
                        DestinationRepository.TravelCount::getTravelId,
                        DestinationRepository.TravelCount::getTotal));
        Map<UUID, String> mediaUrls = mediaRepository.findTravelMediaByTravelIds(ids).stream()
                .collect(Collectors.toMap(
                        MediaRepository.TravelMedia::getTravelId,
                        MediaRepository.TravelMedia::getMediaUrl,
                        (first, ignored) -> first));
        return ids.stream()
                .map(travels::get)
                .filter(Objects::nonNull)
                .map(travel -> new TravelSummaryDto(
                        travel.getId(),
                        travel.getTitle(),
                        travel.getStartDate(),
                        travel.getEndDate(),
                        travel.getBasePrice(),
                        travel.getDiscountPercent(),
                        travel.getStatus(),
                        destinationCounts.getOrDefault(travel.getId(), 0L),
                        mediaUrls.get(travel.getId())))
                .toList();
    }

    private static String escapeWildcard(String text) {
        return text.replace("\\", "\\\\")
                .replace("*", "\\*")
                .replace("?", "\\?");
    }
}
