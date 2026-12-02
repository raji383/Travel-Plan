package travel_plan.travel.specification;

import java.time.LocalDate;

import org.springframework.data.jpa.domain.Specification;

import jakarta.persistence.criteria.JoinType;
import travel_plan.travel.model.Transportation;
import travel_plan.travel.model.Travel;
import travel_plan.travel.model.enums.TransportType;
import travel_plan.travel.model.enums.TravelStatus;

public class TravelSpecification {

    // Search by title or description
    public static Specification<Travel> hasKeyword(String q) {
        return (root, query, cb) -> {

            String pattern = "%" + q.toLowerCase() + "%";

            return cb.or(
                cb.like(cb.lower(root.get("title")), pattern),
                cb.like(cb.lower(root.get("description")), pattern)
            );
        };
    }

    // Filter by travel status
    public static Specification<Travel> hasStatus(TravelStatus status) {
        return (root, query, cb) ->
                cb.equal(root.get("status"), status);
    }

    // Find travels overlapping the requested start date
    public static Specification<Travel> startsAfterOrOn(LocalDate date) {
        return (root, query, cb) ->
                cb.greaterThanOrEqualTo(root.get("endDate"), date);
    }

    // Find travels overlapping the requested end date
    public static Specification<Travel> endsBeforeOrOn(LocalDate date) {
        return (root, query, cb) ->
                cb.lessThanOrEqualTo(root.get("startDate"), date);
    }

    // Filter by transportation type
    public static Specification<Travel> hasTransportType(
            TransportType transportType) {

        return (root, query, cb) -> {

            jakarta.persistence.criteria.Join<Travel, Transportation> transportation =
                    root.join("transportations", JoinType.INNER);

            query.distinct(true);

            return cb.equal(
                    transportation.get("type"),
                    transportType
            );
        };
    }
}
