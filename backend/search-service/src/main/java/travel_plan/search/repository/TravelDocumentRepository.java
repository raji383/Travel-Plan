package travel_plan.search.repository;

import java.util.UUID;

import org.springframework.data.elasticsearch.repository.ElasticsearchRepository;
import org.springframework.stereotype.Repository;

import travel_plan.search.document.TravelDocument;

@Repository
public interface TravelDocumentRepository
        extends ElasticsearchRepository<TravelDocument, UUID> {
}
