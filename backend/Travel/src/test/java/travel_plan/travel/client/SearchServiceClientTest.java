package travel_plan.travel.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.test.web.client.RequestMatcher;
import org.springframework.web.client.RestClient;

import travel_plan.travel.dto.response.TravelSummaryDto;
import travel_plan.travel.dto.response.TravelSuggestionDto;
import travel_plan.travel.model.enums.TravelStatus;
import travel_plan.travel.model.enums.TransportType;

class SearchServiceClientTest {

    private static final String PAGE_JSON = """
            {"content":[{"id":"%s","title":"Coastal trip","startDate":"2026-01-01","endDate":"2026-01-10",
            "basePrice":100,"discountPercent":10,"status":"PUBLISHED","destinationCount":2,"mediaUrl":"media"}],
            "page":0,"size":10,"totalElements":1,"totalPages":1}
            """;

    @Test
    void searchTravelsSendsAllFiltersAndParsesPage() {
        UUID travelId = UUID.randomUUID();
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        SearchServiceClient client = new SearchServiceClient(builder, "");
        server.expect(query("/api/search/travels",
                        "q=coast", "status=PUBLISHED", "startDate=2026-01-01", "endDate=2026-01-10",
                        "transportType=FLIGHT", "minPrice=100", "maxPrice=500",
                        "sort=price-asc", "page=1", "size=5"))
                .andRespond(withSuccess(PAGE_JSON.formatted(travelId), MediaType.APPLICATION_JSON));

        var result = client.searchTravels("coast", TravelStatus.PUBLISHED,
                LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 10), TransportType.FLIGHT,
                new BigDecimal("100"), new BigDecimal("500"), "price-asc", 1, 5);

        assertThat(result.content()).containsExactly(new TravelSummaryDto(travelId, "Coastal trip",
                LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 10), new BigDecimal("100"),
                new BigDecimal("10"), TravelStatus.PUBLISHED, 2, "media"));
        assertThat(result.totalPages()).isEqualTo(1);
        server.verify();
    }

    @Test
    void searchTravelsOmitsBlankAndNullOptionalFilters() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        SearchServiceClient client = new SearchServiceClient(builder, "");
        String emptyPage = """
                {"content":[],"page":0,"size":10,"totalElements":0,"totalPages":0}
                """;
        server.expect(query("/api/search/travels", "sort=date", "page=0", "size=10"))
                .andRespond(withSuccess(emptyPage, MediaType.APPLICATION_JSON));
        server.expect(query("/api/search/travels", "sort=date", "page=0", "size=10"))
                .andRespond(withSuccess(emptyPage, MediaType.APPLICATION_JSON));

        assertThat(client.searchTravels(null, null, null, null, null, null, null, "date", 0, 10).content())
                .isEmpty();
        assertThat(client.searchTravels("   ", null, null, null, null, null, null, "date", 0, 10).content())
                .isEmpty();
        server.verify();
    }

    @Test
    void searchTravelsByIdsReturnsEmptyPageForNullOrEmptyIds() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        SearchServiceClient client = new SearchServiceClient(builder, "");

        assertThat(client.searchTravelsByIds(null, null, null, null, null, null, null, null, "date", 2, 5)
                .totalElements()).isZero();
        assertThat(client.searchTravelsByIds(List.of(), null, null, null, null, null, null, null, "date", 2, 5)
                .page()).isEqualTo(2);
        server.verify();
    }

    @Test
    void searchTravelsByIdsSendsJoinedIdsAndParsesPage() {
        UUID firstId = UUID.randomUUID();
        UUID secondId = UUID.randomUUID();
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        SearchServiceClient client = new SearchServiceClient(builder, "");
        server.expect(query("/api/search/travels",
                        "travelIds=" + firstId + "," + secondId,
                        "q=coast", "status=DRAFT", "startDate=2026-01-01", "endDate=2026-01-10",
                        "transportType=TRAIN", "minPrice=50", "maxPrice=200",
                        "sort=date", "page=0", "size=10"))
                .andRespond(withSuccess(PAGE_JSON.formatted(firstId), MediaType.APPLICATION_JSON));

        var result = client.searchTravelsByIds(List.of(firstId, secondId), "coast", TravelStatus.DRAFT,
                LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 10), TransportType.TRAIN,
                new BigDecimal("50"), new BigDecimal("200"), "date", 0, 10);

        assertThat(result.content()).hasSize(1);
        assertThat(result.content().get(0).id()).isEqualTo(firstId);
        server.verify();
    }

    @Test
    void searchTravelsByIdsOmitsBlankQueryAndNullOptionalFilters() {
        UUID travelId = UUID.randomUUID();
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        SearchServiceClient client = new SearchServiceClient(builder, "");
        String emptyPage = "{\"content\":[],\"page\":0,\"size\":10,\"totalElements\":0,\"totalPages\":0}";
        server.expect(request -> {
                    assertThat(request.getURI().getPath()).isEqualTo("/api/search/travels");
                    assertThat(request.getURI().getQuery())
                            .contains("travelIds=" + travelId, "sort=date", "page=0", "size=10")
                            .doesNotContain("q=", "status=", "startDate=", "endDate=",
                                    "transportType=", "minPrice=", "maxPrice=");
                })
                .andRespond(withSuccess(emptyPage, MediaType.APPLICATION_JSON));
        server.expect(request -> assertThat(request.getURI().getQuery()).doesNotContain("q="))
                .andRespond(withSuccess(emptyPage, MediaType.APPLICATION_JSON));

        assertThat(client.searchTravelsByIds(List.of(travelId), "  ", null, null, null,
                null, null, null, "date", 0, 10).content()).isEmpty();
        assertThat(client.searchTravelsByIds(List.of(travelId), null, null, null, null,
                null, null, null, "date", 0, 10).content()).isEmpty();
        server.verify();
    }

    @Test
    void getSuggestionsReturnsEmptyForShortOrBlankQueries() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        SearchServiceClient client = new SearchServiceClient(builder, "");

        assertThat(client.getSuggestions(null)).isEmpty();
        assertThat(client.getSuggestions("  ")).isEmpty();
        assertThat(client.getSuggestions(" a ")).isEmpty();
        server.verify();
    }

    @Test
    void getSuggestionsCallsEndpointAndParsesResults() {
        UUID id = UUID.randomUUID();
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        SearchServiceClient client = new SearchServiceClient(builder, "");
        server.expect(query("/api/search/suggestions", "q=rab"))
                .andRespond(withSuccess(
                        "[{\"id\":\"" + id + "\",\"title\":\"Rabat\",\"type\":\"DESTINATION\"}]",
                        MediaType.APPLICATION_JSON));

        assertThat(client.getSuggestions("rab")).containsExactly(
                new TravelSuggestionDto(id, "Rabat", TravelSuggestionDto.Type.DESTINATION));
        server.verify();
    }

    private static RequestMatcher query(String path, String... queryParts) {
        return request -> {
            assertThat(request.getMethod().name()).isEqualTo("GET");
            assertThat(request.getURI().getPath()).isEqualTo(path);
            assertThat(request.getURI().getQuery()).contains(queryParts);
        };
    }
}
