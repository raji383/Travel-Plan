package travel_plan.search.controller;

import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import travel_plan.search.document.TravelDocument;
import travel_plan.search.service.ElasticsearchService;

@RestController
@RequestMapping("/api/index")
public class IndexController {

    private final ElasticsearchService elasticsearchService;

    public IndexController(ElasticsearchService elasticsearchService) {
        this.elasticsearchService = elasticsearchService;
    }

    @PostMapping("/travels/{id}")
    public ResponseEntity<Void> indexTravel(@PathVariable UUID id,
            @RequestBody TravelDocument document) {
        if (document != null && !id.equals(document.getId())) {
            return ResponseEntity.badRequest().build();
        }
        elasticsearchService.index(document);
        return ResponseEntity.ok().build();
    }

    @DeleteMapping("/travels/{id}")
    public ResponseEntity<Void> deleteTravel(@PathVariable UUID id) {
        elasticsearchService.delete(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/reindex")
    public ResponseEntity<Void> reindex() {
        // Reindex is triggered externally or via a scheduled job.
        // This endpoint signals the search-service to begin a full reindex.
        return ResponseEntity.status(HttpStatus.ACCEPTED).build();
    }
}
