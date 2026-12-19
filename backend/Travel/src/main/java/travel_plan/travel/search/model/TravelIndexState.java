package travel_plan.travel.search.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "travel_index_state")
@Getter
@NoArgsConstructor
public class TravelIndexState {

    public static final String INDEX_NAME = "travels";

    @Id
    @Column(name = "index_name", length = 128)
    private String indexName;

    @Column(name = "reindex_enqueued", nullable = false)
    private boolean reindexEnqueued;

    public TravelIndexState(String indexName) {
        this.indexName = indexName;
        this.reindexEnqueued = false;
    }

    public void markReindexEnqueued() {
        reindexEnqueued = true;
    }
}
