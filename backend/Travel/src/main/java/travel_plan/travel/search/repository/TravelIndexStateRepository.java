package travel_plan.travel.search.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;
import travel_plan.travel.search.model.TravelIndexState;

public interface TravelIndexStateRepository extends JpaRepository<TravelIndexState, String> {

    @Modifying
    @Query(value = """
            insert into travel_index_state (index_name, reindex_enqueued)
            values (:indexName, false)
            on conflict (index_name) do nothing
            """, nativeQuery = true)
    int insertIfMissing(@Param("indexName") String indexName);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select state from TravelIndexState state where state.indexName = :indexName")
    Optional<TravelIndexState> lockByIndexName(@Param("indexName") String indexName);
}
