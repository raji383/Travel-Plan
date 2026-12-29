package travel_plan.travel.client;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withException;

import java.io.IOException;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import travel_plan.travel.exceptions.ApiException;
import travel_plan.travel.search.TravelIndexDocument;

class SearchIndexingClientTest {

    @Test
    void indexTravelPostsDocumentToSearchService() {
        UUID travelId = UUID.randomUUID();
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        SearchIndexingClient client = new SearchIndexingClient(builder, "internal-test");
        TravelIndexDocument document = new TravelIndexDocument();
        document.setId(travelId);
        document.setTitle("Trip");
        server.expect(requestTo("http://search-service/api/index/travels/" + travelId))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().json("{\"id\":\"" + travelId + "\",\"title\":\"Trip\"}"))
                .andRespond(withSuccess());

        client.indexTravel(travelId, document);

        server.verify();
    }

    @Test
    void indexTravelThrowsBadGatewayOnErrorResponse() {
        UUID travelId = UUID.randomUUID();
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        SearchIndexingClient client = new SearchIndexingClient(builder, "internal-test");
        server.expect(requestTo("http://search-service/api/index/travels/" + travelId))
                .andRespond(withServerError());

        assertThatThrownBy(() -> client.indexTravel(travelId, new TravelIndexDocument()))
                .isInstanceOf(ApiException.class)
                .extracting("status")
                .isEqualTo(HttpStatus.BAD_GATEWAY);
        server.verify();
    }

    @Test
    void indexTravelThrowsBadGatewayWhenSearchServiceUnavailable() {
        UUID travelId = UUID.randomUUID();
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        SearchIndexingClient client = new SearchIndexingClient(builder, "internal-test");
        server.expect(requestTo("http://search-service/api/index/travels/" + travelId))
                .andRespond(withException(new IOException("connection refused")));

        assertThatThrownBy(() -> client.indexTravel(travelId, new TravelIndexDocument()))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("Search service unavailable")
                .extracting("status")
                .isEqualTo(HttpStatus.BAD_GATEWAY);
        server.verify();
    }

    @Test
    void deleteTravelFromIndexDeletesDocument() {
        UUID travelId = UUID.randomUUID();
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        SearchIndexingClient client = new SearchIndexingClient(builder, "internal-test");
        server.expect(requestTo("http://search-service/api/index/travels/" + travelId))
                .andExpect(method(HttpMethod.DELETE))
                .andRespond(withSuccess());

        client.deleteTravelFromIndex(travelId);

        server.verify();
    }

    @Test
    void deleteTravelFromIndexThrowsBadGatewayOnErrorResponse() {
        UUID travelId = UUID.randomUUID();
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        SearchIndexingClient client = new SearchIndexingClient(builder, "internal-test");
        server.expect(requestTo("http://search-service/api/index/travels/" + travelId))
                .andRespond(withServerError());

        assertThatThrownBy(() -> client.deleteTravelFromIndex(travelId))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("Search service deletion failed")
                .extracting("status")
                .isEqualTo(HttpStatus.BAD_GATEWAY);
        server.verify();
    }

    @Test
    void deleteTravelFromIndexThrowsBadGatewayWhenSearchServiceUnavailable() {
        UUID travelId = UUID.randomUUID();
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        SearchIndexingClient client = new SearchIndexingClient(builder, "internal-test");
        server.expect(requestTo("http://search-service/api/index/travels/" + travelId))
                .andRespond(withException(new IOException("connection refused")));

        assertThatThrownBy(() -> client.deleteTravelFromIndex(travelId))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("Search service unavailable")
                .extracting("status")
                .isEqualTo(HttpStatus.BAD_GATEWAY);
        server.verify();
    }
}
