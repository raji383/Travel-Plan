package travel_plan.travel.search.service;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.data.elasticsearch.core.ElasticsearchOperations;
import org.springframework.data.elasticsearch.core.IndexOperations;
import org.springframework.stereotype.Component;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import travel_plan.travel.search.document.TravelDocument;

@Component
@RequiredArgsConstructor
@Slf4j
public class TravelIndexInitializer implements ApplicationRunner {

    private final ElasticsearchOperations elasticsearchOperations;
    private final TravelIndexOutboxService travelIndexOutboxService;

    @Override
    public void run(ApplicationArguments args) {
        try {
            ensureIndex();
        } catch (Exception exception) {
            log.error("Could not initialize the Elasticsearch travels index; indexing will retry", exception);
        }
        travelIndexOutboxService.enqueueReindexAll();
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
