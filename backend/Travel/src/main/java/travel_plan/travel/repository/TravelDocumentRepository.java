
package travel_plan.travel.repository;

import java.util.UUID;

import org.springframework.data.elasticsearch.repository.ElasticsearchRepository;

import travel_plan.travel.search.document.TravelDocument;

public interface TravelDocumentRepository
        extends ElasticsearchRepository<TravelDocument, UUID> {
}
