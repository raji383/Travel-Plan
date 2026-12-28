package travel_plan.travel.repository;

import java.util.Optional;
import java.util.UUID;
import java.time.LocalDate;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;
import travel_plan.travel.model.Travel;
import travel_plan.travel.model.enums.TravelStatus;

public interface TravelRepository extends JpaRepository<Travel, UUID>, JpaSpecificationExecutor<Travel> {

  boolean existsByCreatedBy(String createdBy);

  boolean existsByCreatedByAndStatus(String createdBy, TravelStatus status);

  long countByCreatedByAndStatus(String createdBy, TravelStatus status);

  @Query("select count(t) from Travel t where t.createdBy = :managerId and t.status <> :draft and t.status <> :cancelled and t.endDate < :today")
  long countCompletedByManager(@Param("managerId") String managerId,
      @Param("draft") TravelStatus draft,
      @Param("cancelled") TravelStatus cancelled,
      @Param("today") LocalDate today);

  List<Travel> findByStatusAndEndDateLessThanEqual(TravelStatus status, LocalDate endDate);

  @Query("select t from Travel t where lower(t.title) like lower(concat('%', :q, '%')) order by t.title")
  java.util.List<Travel> findTitleSuggestions(@Param("q") String q, org.springframework.data.domain.Pageable pageable);

  @Query("select t from Travel t left join fetch t.destinations where t.id = :id")
  Optional<Travel> findDetailById(@Param("id") UUID id);

  @Query("select t from Travel t left join fetch t.transportations where t.id = :id")
  Optional<Travel> findWithTransportationsById(@Param("id") UUID id);

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select t from Travel t where t.id = :id")
  Optional<Travel> findByIdForUpdate(@Param("id") UUID id);

  @Query("select t from Travel t where t.createdBy = :ownerId order by t.createdAt desc")
  List<Travel> findByCreatedBy(@Param("ownerId") String ownerId);

  @Query("select count(t) from Travel t where t.createdBy = :ownerId")
  long countByCreatedBy(@Param("ownerId") String ownerId);

}
