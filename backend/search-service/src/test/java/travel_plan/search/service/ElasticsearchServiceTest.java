package travel_plan.search.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Sort;
import org.springframework.data.elasticsearch.client.elc.NativeQuery;
import org.springframework.data.elasticsearch.core.ElasticsearchOperations;
import org.springframework.data.elasticsearch.core.SearchHit;
import org.springframework.data.elasticsearch.core.SearchHits;

import travel_plan.search.client.TravelSummaryClient;
import travel_plan.search.document.TravelDocument;
import travel_plan.search.dto.response.TravelSuggestionDto;
import travel_plan.search.dto.response.TravelSummaryDto;
import travel_plan.search.model.enums.TravelStatus;
import travel_plan.search.model.enums.TransportType;
import travel_plan.search.repository.TravelDocumentRepository;

@ExtendWith(MockitoExtension.class)
class ElasticsearchServiceTest {

    @Mock private ElasticsearchOperations elasticsearchOperations;
    @Mock private TravelDocumentRepository travelDocumentRepository;
    @Mock private TravelSummaryClient travelSummaryClient;
    @InjectMocks private ElasticsearchService elasticsearchService;

    @Test
    void sixArgumentSearchDelegatesAndReturnsEmptyPage() {
        whenSearchHits(List.of(), 0);
        when(travelSummaryClient.getTravelSummariesByIds(List.of())).thenReturn(List.of());

        var result = elasticsearchService.search("coast", TravelStatus.PUBLISHED,
                LocalDate.of(2026, 1, 1), LocalDate.of(2026, 2, 1), TransportType.FLIGHT, 0, 10);

        assertThat(result.page()).isZero();
        assertThat(result.size()).isEqualTo(10);
        assertThat(result.totalElements()).isZero();
        assertThat(result.totalPages()).isZero();
        verify(elasticsearchOperations).search(any(NativeQuery.class), eq(TravelDocument.class));
        verify(travelSummaryClient).getTravelSummariesByIds(List.of());
    }

    @Test
    void searchAppliesAllFiltersAndComputesTotalPages() {
        UUID travelId = UUID.randomUUID();
        UUID requestedId = UUID.randomUUID();
        TravelDocument document = document(travelId, "Coastal trip");
        TravelSummaryDto summary = summary(travelId, "Coastal trip");
        whenSearchHits(List.of(document), 5);
        when(travelSummaryClient.getTravelSummariesByIds(List.of(travelId))).thenReturn(List.of(summary));

        var result = elasticsearchService.search(
                "  *coast?\\  ", TravelStatus.PUBLISHED,
                LocalDate.of(2026, 1, 1), LocalDate.of(2026, 2, 1),
                TransportType.FLIGHT, new BigDecimal("100"), new BigDecimal("500"),
                List.of(requestedId), "price-asc", 1, 2);

        assertThat(result.content()).containsExactly(summary);
        assertThat(result.page()).isEqualTo(1);
        assertThat(result.size()).isEqualTo(2);
        assertThat(result.totalElements()).isEqualTo(5);
        assertThat(result.totalPages()).isEqualTo(3);
        verify(travelSummaryClient).getTravelSummariesByIds(List.of(travelId));
    }

    @Test
    void searchSortsByDateByDefaultAndPreservesHitOrder() {
        UUID laterId = UUID.randomUUID();
        UUID earlierId = UUID.randomUUID();
        TravelSummaryDto later = summary(laterId, "Later");
        TravelSummaryDto earlier = summary(earlierId, "Earlier");
        whenSearchHits(List.of(document(laterId, "Later"), document(earlierId, "Earlier")), 2);
        when(travelSummaryClient.getTravelSummariesByIds(List.of(laterId, earlierId)))
                .thenReturn(List.of(later, earlier));

        var result = elasticsearchService.search(
                null, null, null, null, null, null, null, null, "date", 0, 10);

        assertThat(result.content()).containsExactly(later, earlier);
        NativeQuery query = captureSearchQuery();
        Sort sort = query.getPageable().getSort();
        assertThat(sort.getOrderFor("startDate")).isNotNull()
                .extracting(Sort.Order::getDirection).isEqualTo(Sort.Direction.ASC);
        assertThat(sort.getOrderFor("createdAt")).isNotNull()
                .extracting(Sort.Order::getDirection).isEqualTo(Sort.Direction.DESC);
    }

    @Test
    void searchSortsByPriceAscendingAndDescending() {
        whenSearchHits(List.of(), 0);
        when(travelSummaryClient.getTravelSummariesByIds(List.of())).thenReturn(List.of());

        elasticsearchService.search(
                null, null, null, null, null, null, null, null, "price-asc", 0, 10);
        Sort ascending = captureSearchQuery().getPageable().getSort();
        assertThat(ascending.getOrderFor("finalPrice")).isNotNull()
                .extracting(Sort.Order::getDirection).isEqualTo(Sort.Direction.ASC);
        assertThat(ascending.getOrderFor("startDate")).isNotNull()
                .extracting(Sort.Order::getDirection).isEqualTo(Sort.Direction.ASC);
        assertThat(ascending.getOrderFor("createdAt")).isNotNull()
                .extracting(Sort.Order::getDirection).isEqualTo(Sort.Direction.DESC);

        elasticsearchService.search(
                null, null, null, null, null, null, null, null, "price-desc", 0, 10);
        Sort descending = captureSearchQuery().getPageable().getSort();
        assertThat(descending.getOrderFor("finalPrice")).isNotNull()
                .extracting(Sort.Order::getDirection).isEqualTo(Sort.Direction.DESC);
        assertThat(descending.getOrderFor("startDate")).isNotNull()
                .extracting(Sort.Order::getDirection).isEqualTo(Sort.Direction.ASC);
        assertThat(descending.getOrderFor("createdAt")).isNotNull()
                .extracting(Sort.Order::getDirection).isEqualTo(Sort.Direction.DESC);
    }

    @Test
    void searchHandlesSinglePriceBoundsSortVariantsAndNullDocumentIds() {
        UUID validId = UUID.randomUUID();
        TravelSummaryDto summary = summary(validId, "Trip");
        whenSearchHits(List.of(document(null, "No id"), document(validId, "Trip")), 1);
        when(travelSummaryClient.getTravelSummariesByIds(List.of(validId))).thenReturn(List.of(summary));

        var minOnly = elasticsearchService.search(
                null, null, null, null, null, new BigDecimal("50"), null,
                List.of(), "price-desc", 0, 10);
        assertThat(minOnly.totalPages()).isEqualTo(1);
        assertThat(minOnly.content()).containsExactly(summary);

        whenSearchHits(List.of(), 0);
        when(travelSummaryClient.getTravelSummariesByIds(List.of())).thenReturn(List.of());
        var maxOnly = elasticsearchService.search(
                "   ", null, null, null, null, null, new BigDecimal("500"),
                null, "date", 0, 10);
        assertThat(maxOnly.totalPages()).isZero();
    }

    @Test
    void searchRejectsInvalidParameters() {
        assertThatThrownBy(() -> elasticsearchService.search(null, null, null, null, null, -1, 10))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Invalid page or size");
        assertThatThrownBy(() -> elasticsearchService.search(null, null, null, null, null, 0, 0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> elasticsearchService.search(null, null, null, null, null, 0, 101))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> elasticsearchService.search(null, null,
                LocalDate.of(2026, 3, 1), LocalDate.of(2026, 1, 1), null, 0, 10))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Start date cannot be after end date");
        assertThatThrownBy(() -> elasticsearchService.search(
                null, null, null, null, null, new BigDecimal("-1"), null,
                null, "date", 0, 10))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Invalid price range");
        assertThatThrownBy(() -> elasticsearchService.search(
                null, null, null, null, null, null, new BigDecimal("-1"),
                null, "date", 0, 10))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> elasticsearchService.search(
                null, null, null, null, null, new BigDecimal("200"), new BigDecimal("100"),
                null, "date", 0, 10))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> elasticsearchService.search(
                null, null, null, null, null, null, null, null, "invalid", 0, 10))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Invalid sort option");

        verifyNoInteractions(elasticsearchOperations, travelSummaryClient);
    }

    @Test
    void searchWrapsElasticsearchFailures() {
        when(elasticsearchOperations.search(any(NativeQuery.class), eq(TravelDocument.class)))
                .thenThrow(new RuntimeException("cluster down"));

        assertThatThrownBy(() -> elasticsearchService.search(null, null, null, null, null, 0, 10))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Elasticsearch search unavailable")
                .hasCauseInstanceOf(RuntimeException.class);
        verifyNoInteractions(travelSummaryClient);
    }

    @Test
    void suggestReturnsEmptyForBlankOrTooShortQueries() {
        assertThat(elasticsearchService.suggest(null)).isEmpty();
        assertThat(elasticsearchService.suggest("   ")).isEmpty();
        assertThat(elasticsearchService.suggest(" a ")).isEmpty();
        verifyNoInteractions(elasticsearchOperations);
    }

    @Test
    void suggestDeduplicatesTravelAndDestinationSuggestions() {
        UUID travelId = UUID.randomUUID();
        UUID destinationId = UUID.randomUUID();
        UUID marrakechId = UUID.randomUUID();
        UUID casablancaId = UUID.randomUUID();
        UUID tangierId = UUID.randomUUID();
        TravelDocument first = document(travelId, "Rabat");
        first.setDestinationCities(List.of("Rabat", "Marrakech"));
        first.setDestinationCountries(List.of("Morocco", "Morocco"));
        first.setDestinationIds(List.of(destinationId));
        TravelDocument duplicate = document(UUID.randomUUID(), "rabat");
        duplicate.setDestinationCities(List.of("Rabat", "Marrakech", "Casablanca"));
        duplicate.setDestinationCountries(List.of("Morocco", "Morocco", "Morocco"));
        duplicate.setDestinationIds(List.of(UUID.randomUUID(), marrakechId, casablancaId));
        TravelDocument incomplete = document(null, null);
        incomplete.setDestinationCities(List.of("Tangier"));
        incomplete.setDestinationCountries(List.of("Morocco"));
        incomplete.setDestinationIds(List.of(tangierId));
        whenSearchHits(List.of(first, duplicate, incomplete), 3);

        List<TravelSuggestionDto> suggestions = elasticsearchService.suggest("  rab  ");

        assertThat(suggestions).containsExactly(
                new TravelSuggestionDto(travelId, "Rabat", TravelSuggestionDto.Type.TRAVEL),
                new TravelSuggestionDto(destinationId, "Rabat, Morocco", TravelSuggestionDto.Type.DESTINATION),
                new TravelSuggestionDto(marrakechId, "Marrakech, Morocco", TravelSuggestionDto.Type.DESTINATION),
                new TravelSuggestionDto(casablancaId, "Casablanca, Morocco", TravelSuggestionDto.Type.DESTINATION),
                new TravelSuggestionDto(tangierId, "Tangier, Morocco", TravelSuggestionDto.Type.DESTINATION));
    }

    @Test
    void suggestHandlesNullDestinationListsAndStopsAtLimit() {
        UUID travelId = UUID.randomUUID();
        TravelDocument noDestinations = document(travelId, "Atlas");
        TravelDocument manyDestinations = document(UUID.randomUUID(), "Coast");
        List<String> cities = IntStream.range(0, 15).mapToObj(i -> "City" + i).toList();
        List<String> countries = IntStream.range(0, 15).mapToObj(i -> "Country" + i).toList();
        List<UUID> destinationIds = IntStream.range(0, 15)
                .mapToObj(i -> UUID.randomUUID()).toList();
        manyDestinations.setDestinationCities(cities);
        manyDestinations.setDestinationCountries(countries);
        manyDestinations.setDestinationIds(destinationIds);
        whenSearchHits(List.of(noDestinations, manyDestinations), 2);

        List<TravelSuggestionDto> suggestions = elasticsearchService.suggest("at");

        assertThat(suggestions).hasSize(10);
        assertThat(suggestions.get(0)).isEqualTo(
                new TravelSuggestionDto(travelId, "Atlas", TravelSuggestionDto.Type.TRAVEL));
        assertThat(suggestions.get(1).title()).isEqualTo("Coast");
        assertThat(suggestions.get(2)).isEqualTo(new TravelSuggestionDto(
                destinationIds.get(0), "City0, Country0", TravelSuggestionDto.Type.DESTINATION));
        assertThat(suggestions.get(9)).isEqualTo(new TravelSuggestionDto(
                destinationIds.get(7), "City7, Country7", TravelSuggestionDto.Type.DESTINATION));
    }

    @Test
    void suggestWrapsElasticsearchFailures() {
        when(elasticsearchOperations.search(any(NativeQuery.class), eq(TravelDocument.class)))
                .thenThrow(new RuntimeException("cluster down"));

        assertThatThrownBy(() -> elasticsearchService.suggest("rab"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Elasticsearch suggestions unavailable")
                .hasCauseInstanceOf(RuntimeException.class);
    }

    @Test
    void indexIgnoresNullsSavesDocumentAndDeletesById() {
        UUID travelId = UUID.randomUUID();
        TravelDocument document = document(travelId, "Trip");

        elasticsearchService.index(null);
        verifyNoInteractions(travelDocumentRepository);

        elasticsearchService.index(document);
        verify(travelDocumentRepository).save(document);

        elasticsearchService.indexById(travelId);
        elasticsearchService.delete(travelId);
        verify(travelDocumentRepository).deleteById(travelId);
    }

    private NativeQuery captureSearchQuery() {
        ArgumentCaptor<NativeQuery> queryCaptor = ArgumentCaptor.forClass(NativeQuery.class);
        verify(elasticsearchOperations, org.mockito.Mockito.atLeastOnce())
                .search(queryCaptor.capture(), eq(TravelDocument.class));
        return queryCaptor.getValue();
    }

    @SuppressWarnings("unchecked")
    private void whenSearchHits(List<TravelDocument> documents, long total) {
        List<SearchHit<TravelDocument>> searchHits = new ArrayList<>();
        for (TravelDocument document : documents) {
            SearchHit<TravelDocument> hit = mock(SearchHit.class);
            when(hit.getContent()).thenReturn(document);
            searchHits.add(hit);
        }
        SearchHits<TravelDocument> hits = mock(SearchHits.class);
        when(hits.getSearchHits()).thenReturn(searchHits);
        lenient().when(hits.getTotalHits()).thenReturn(total);
        when(elasticsearchOperations.search(any(NativeQuery.class), eq(TravelDocument.class)))
                .thenReturn(hits);
    }

    private static TravelDocument document(UUID id, String title) {
        TravelDocument document = new TravelDocument();
        document.setId(id);
        document.setTitle(title);
        return document;
    }

    private static TravelSummaryDto summary(UUID id, String title) {
        return new TravelSummaryDto(id, title, LocalDate.of(2026, 1, 1),
                LocalDate.of(2026, 1, 10), BigDecimal.TEN, BigDecimal.ZERO,
                TravelStatus.PUBLISHED, 2, "media-url");
    }
}
