package travel_plan.travel.repository;

import java.time.LocalDate;
import java.util.Collection;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import travel_plan.travel.dto.response.TravelSummaryDto;
import travel_plan.travel.model.Travel;
import travel_plan.travel.model.enums.TravelStatus;

public interface TravelRepository extends JpaRepository<Travel, UUID>, JpaSpecificationExecutor<Travel> {

  @Query(value = """
      select new travel_plan.travel.dto.response.TravelSummaryDto(
          t.id, t.title, t.startDate, t.endDate, t.basePrice, t.discountPercent, t.status,
          (select count(d) from Destination d where d.travel = t))
      from Travel t
      where lower(t.title) like :pattern
        and t.status in :statuses
        and t.startDate >= :startDate
        and t.endDate <= :endDate
      """, countQuery = """
      select count(t) from Travel t
      where lower(t.title) like :pattern
        and t.status in :statuses
        and t.startDate >= :startDate
        and t.endDate <= :endDate
      """)
  Page<TravelSummaryDto> findSummaries(@Param("pattern") String pattern,
      @Param("statuses") Collection<TravelStatus> statuses,
      @Param("startDate") LocalDate startDate,
      @Param("endDate") LocalDate endDate,
      Pageable pageable);

  @Query("select t from Travel t left join fetch t.destinations where t.id = :id")
  Optional<Travel> findDetailById(@Param("id") UUID id);

}
