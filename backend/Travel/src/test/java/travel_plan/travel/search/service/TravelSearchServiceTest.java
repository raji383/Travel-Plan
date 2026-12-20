package travel_plan.travel.search.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.elasticsearch.core.ElasticsearchOperations;
import org.springframework.data.elasticsearch.core.SearchHit;
import org.springframework.data.elasticsearch.core.SearchHits;
import org.springframework.data.elasticsearch.core.query.Query;
import org.springframework.data.jpa.domain.Specification;

import travel_plan.travel.exceptions.ApiException;
import travel_plan.travel.model.Travel;
import travel_plan.travel.model.enums.TransportType;
import travel_plan.travel.model.enums.TravelStatus;
import travel_plan.travel.repository.DestinationRepository;
import travel_plan.travel.repository.MediaRepository;
import travel_plan.travel.repository.TravelRepository;
import travel_plan.travel.search.document.TravelDocument;
import travel_plan.travel.dto.response.TravelSuggestionDto;

@ExtendWith(MockitoExtension.class)
class TravelSearchServiceTest {

    @Mock
    private ElasticsearchOperations elasticsearchOperations;
    @Mock
    private TravelRepository travelRepository;
    @Mock
    private DestinationRepository destinationRepository;
    @Mock
    private MediaRepository mediaRepository;

    @Test
    void searchesElasticsearchThenHydratesCardFieldsFromPostgres() {
        UUID travelId = UUID.randomUUID();
        TravelDocument document = new TravelDocument();
        document.setId(travelId);
        SearchHit<TravelDocument> hit = org.mockito.Mockito.mock(SearchHit.class);
        when(hit.getContent()).thenReturn(document);
        SearchHits<TravelDocument> hits = org.mockito.Mockito.mock(SearchHits.class);
        when(hits.getSearchHits()).thenReturn(List.of(hit));
        when(hits.getTotalHits()).thenReturn(1L);
        when(elasticsearchOperations.search(any(Query.class), eq(TravelDocument.class))).thenReturn(hits);

        Travel travel = new Travel();
        travel.setId(travelId);
        travel.setTitle("Coastal trip");
        travel.setStartDate(LocalDate.of(2026, 7, 1));
        travel.setEndDate(LocalDate.of(2026, 7, 5));
        travel.setBasePrice(BigDecimal.valueOf(100));
        travel.setDiscountPercent(BigDecimal.ZERO);
        travel.setStatus(TravelStatus.PUBLISHED);
        when(travelRepository.findAllById(List.of(travelId))).thenReturn(List.of(travel));
        when(destinationRepository.countByTravelIds(List.of(travelId))).thenReturn(List.of());
        when(mediaRepository.findTravelMediaByTravelIds(List.of(travelId))).thenReturn(List.of());

        var result = service().search("coast", TravelStatus.PUBLISHED,
                LocalDate.of(2026, 7, 1), LocalDate.of(2026, 7, 10),
                TransportType.FLIGHT, 0, 10);

        assertThat(result.totalElements()).isEqualTo(1);
        assertThat(result.content()).singleElement().satisfies(summary -> {
            assertThat(summary.id()).isEqualTo(travelId);
            assertThat(summary.title()).isEqualTo("Coastal trip");
        });
        verify(elasticsearchOperations).search(any(Query.class), eq(TravelDocument.class));
    }

    @Test
    void fallsBackToPostgresWhenElasticsearchIsUnavailable() {
        when(elasticsearchOperations.search(any(Query.class), eq(TravelDocument.class)))
                .thenThrow(new IllegalStateException("Elasticsearch unavailable"));
        when(travelRepository.findAll(
                org.mockito.ArgumentMatchers.<Specification<Travel>>any(),
                any(PageRequest.class)))
                .thenReturn(new PageImpl<>(List.of()));

        var result = service().search("coast", null, null, null, null, 0, 10);

        assertThat(result.content()).isEmpty();
        verify(travelRepository).findAll(
                org.mockito.ArgumentMatchers.<Specification<Travel>>any(), any(PageRequest.class));
    }

    @Test
    void rejectsInvalidPageAndDateRangeBeforeCallingElasticsearch() {
        TravelSearchService service = service();

        assertThatThrownBy(() -> service.search(null, null, null, null, null, -1, 10))
                .isInstanceOf(ApiException.class);
        assertThatThrownBy(() -> service.search(null, null,
                LocalDate.of(2026, 7, 2), LocalDate.of(2026, 7, 1), null, 0, 10))
                .isInstanceOf(ApiException.class);
        verifyNoInteractions(elasticsearchOperations);
    }

    @Test
    void suggestionsSkipBlankAndShortQueries() {
        assertThat(service().suggest("  ")).isEmpty();
        assertThat(service().suggest("x")).isEmpty();
        verifyNoInteractions(elasticsearchOperations, travelRepository, destinationRepository);
    }

    @Test
    void suggestsTravelTitleAndMatchingDestinationNames() {
        UUID id = UUID.randomUUID();
        TravelDocument doc = new TravelDocument();
        doc.setId(id);
        doc.setTitle("Rabat Escape");
        doc.setDestinationCities(List.of("Rabat"));
        doc.setDestinationCountries(List.of("Morocco"));
        doc.setDestinationIds(List.of(UUID.randomUUID()));
        SearchHit<TravelDocument> hit = org.mockito.Mockito.mock(SearchHit.class);
        when(hit.getContent()).thenReturn(doc);
        SearchHits<TravelDocument> hits = org.mockito.Mockito.mock(SearchHits.class);
        when(hits.getSearchHits()).thenReturn(List.of(hit));
        when(elasticsearchOperations.search(any(Query.class), eq(TravelDocument.class))).thenReturn(hits);

        List<TravelSuggestionDto> result = service().suggest("Rabat");

        assertThat(result).containsExactly(
                new TravelSuggestionDto(id, "Rabat Escape", TravelSuggestionDto.Type.TRAVEL),
                new TravelSuggestionDto(id, "Rabat", TravelSuggestionDto.Type.DESTINATION),
                new TravelSuggestionDto(id, "Morocco", TravelSuggestionDto.Type.DESTINATION));
    }

    @Test
    void removesDuplicateSuggestionsAndLimitsResultsToTen() {
        List<SearchHit<TravelDocument>> docs = new java.util.ArrayList<>();
        for (int i = 0; i < 6; i++) {
            TravelDocument doc = new TravelDocument();
            doc.setId(UUID.randomUUID());
            doc.setTitle("Trip " + i);
            doc.setDestinationCities(List.of("Shared", "Shared"));
            doc.setDestinationCountries(List.of("Morocco", "Morocco"));
            doc.setDestinationIds(List.of(UUID.randomUUID(), UUID.randomUUID()));
            SearchHit<TravelDocument> hit = org.mockito.Mockito.mock(SearchHit.class);
            when(hit.getContent()).thenReturn(doc);
            docs.add(hit);
        }
        SearchHits<TravelDocument> hits = org.mockito.Mockito.mock(SearchHits.class);
        when(hits.getSearchHits()).thenReturn(docs);
        when(elasticsearchOperations.search(any(Query.class), eq(TravelDocument.class))).thenReturn(hits);

        List<TravelSuggestionDto> result = service().suggest("trip");

        assertThat(result).hasSize(7).doesNotHaveDuplicates();
        assertThat(result).filteredOn(s -> s.title().equals("Shared")).hasSize(1);
    }

    @Test
    void fallsBackToTitleAndDestinationSuggestionsWhenElasticsearchFails() {
        UUID travelId = UUID.randomUUID();
        UUID destinationId = UUID.randomUUID();
        Travel travel = new Travel();
        travel.setId(travelId);
        travel.setTitle("Rabat Tour");
        DestinationRepository.DestinationSuggestion destination = org.mockito.Mockito.mock(DestinationRepository.DestinationSuggestion.class);
        when(destination.getId()).thenReturn(destinationId);
        when(destination.getCity()).thenReturn("Rabat");
        when(destination.getCountry()).thenReturn("Morocco");
        when(elasticsearchOperations.search(any(Query.class), eq(TravelDocument.class)))
                .thenThrow(new IllegalStateException("Elasticsearch unavailable"));
        when(travelRepository.findTitleSuggestions(eq("Rabat"), any(PageRequest.class))).thenReturn(List.of(travel));
        when(destinationRepository.findSuggestions(eq("Rabat"), any(PageRequest.class))).thenReturn(List.of(destination));

        List<TravelSuggestionDto> result = service().suggest("Rabat");

        assertThat(result).containsExactly(
                new TravelSuggestionDto(travelId, "Rabat Tour", TravelSuggestionDto.Type.TRAVEL),
                new TravelSuggestionDto(destinationId, "Rabat, Morocco", TravelSuggestionDto.Type.DESTINATION));
        verify(travelRepository).findTitleSuggestions(eq("Rabat"), any(PageRequest.class));
        verify(destinationRepository).findSuggestions(eq("Rabat"), any(PageRequest.class));
    }

    private TravelSearchService service() {
        return new TravelSearchService(
                elasticsearchOperations, travelRepository, destinationRepository, mediaRepository);
    }
}
