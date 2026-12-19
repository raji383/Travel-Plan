package travel_plan.travel.search.service;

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
import travel_plan.travel.exceptions.ApiException;
import travel_plan.travel.model.Travel;
import travel_plan.travel.model.enums.TravelStatus;
import travel_plan.travel.model.enums.TransportType;
import travel_plan.travel.repository.DestinationRepository;
import travel_plan.travel.repository.MediaRepository;
import travel_plan.travel.repository.TravelRepository;
import travel_plan.travel.search.document.TravelDocument;
import travel_plan.travel.specification.TravelSpecification;

@Service
@Slf4j
@Transactional(readOnly = true)
public class TravelSearchService {

    private final ElasticsearchOperations elasticsearchOperations;
    private final TravelRepository travelRepository;
    private final DestinationRepository destinationRepository;
    private final MediaRepository mediaRepository;

    public TravelSearchService(
            ElasticsearchOperations elasticsearchOperations,
            TravelRepository travelRepository,
            DestinationRepository destinationRepository,
            MediaRepository mediaRepository) {
        this.elasticsearchOperations = elasticsearchOperations;
        this.travelRepository = travelRepository;
        this.destinationRepository = destinationRepository;
        this.mediaRepository = mediaRepository;
    }

    public PageResponse<TravelSummaryDto> search(
            String text,
            TravelStatus status,
            LocalDate startDate,
            LocalDate endDate,
            TransportType transportType,
            int page,
            int size) {
        if (page < 0 || size < 1 || size > 100) {
            throw ApiException.badRequest("Invalid page or size parameters");
        }
        if (startDate != null && endDate != null && startDate.isAfter(endDate)) {
            throw ApiException.badRequest("Start date cannot be after end date");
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

        NativeQuery query = NativeQuery.builder()
                .withQuery(Query.of(builder -> builder.bool(bool.build())))
                .withPageable(PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt")))
                .build();
        SearchHits<TravelDocument> hits;
        try {
            hits = elasticsearchOperations.search(query, TravelDocument.class);
        } catch (RuntimeException exception) {
            log.warn("Elasticsearch travel search failed; using PostgreSQL search as a fallback", exception);
            return searchPostgres(text, status, startDate, endDate, transportType, page, size);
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

    private PageResponse<TravelSummaryDto> searchPostgres(
            String text,
            TravelStatus status,
            LocalDate startDate,
            LocalDate endDate,
            TransportType transportType,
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

        Page<Travel> travelPage = travelRepository.findAll(
                specification,
                PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt")));
        List<UUID> ids = travelPage.getContent().stream().map(Travel::getId).toList();
        List<TravelSummaryDto> content = mapSummariesInSearchOrder(ids, travelPage.getContent());
        return new PageResponse<>(
                content,
                travelPage.getNumber(),
                travelPage.getSize(),
                travelPage.getTotalElements(),
                travelPage.getTotalPages());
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
