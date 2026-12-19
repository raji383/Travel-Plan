package travel_plan.travel.repository;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;
import travel_plan.travel.model.Travel;

public interface TravelRepository extends JpaRepository<Travel, UUID>, JpaSpecificationExecutor<Travel> {

  @Query("select t from Travel t left join fetch t.destinations where t.id = :id")
  Optional<Travel> findDetailById(@Param("id") UUID id);

  @Query("select t from Travel t left join fetch t.transportations where t.id = :id")
  Optional<Travel> findWithTransportationsById(@Param("id") UUID id);

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select t from Travel t where t.id = :id")
  Optional<Travel> findByIdForUpdate(@Param("id") UUID id);


}
