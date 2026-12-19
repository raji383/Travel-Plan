package travel_plan.travel.search.service;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.data.elasticsearch.core.ElasticsearchOperations;
import org.springframework.data.elasticsearch.core.IndexOperations;
import org.springframework.stereotype.Component;
import org.springframework.beans.factory.annotation.Value;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import travel_plan.travel.search.document.TravelDocument;

@Component
@RequiredArgsConstructor
@Slf4j
public class TravelIndexInitializer implements ApplicationRunner {

    private final ElasticsearchOperations elasticsearchOperations;
    private final TravelIndexOutboxService travelIndexOutboxService;

    @Value("${travel.elasticsearch.index-initialization.enabled:true}")
    private boolean initializationEnabled;

    @Override
    public void run(ApplicationArguments args) {
        if (!initializationEnabled) {
            return;
        }
        try {
            ensureIndex();
        } catch (Exception exception) {
            log.error("Could not initialize the Elasticsearch travels index; indexing will retry", exception);
        }
        travelIndexOutboxService.enqueueInitialReindexIfNeeded();
    }

    public void ensureIndex() {
        IndexOperations index = elasticsearchOperations.indexOps(TravelDocument.class);
        if (index.exists()) {
            index.putMapping();
        } else {
            index.createWithMapping();
        }
    }
}
