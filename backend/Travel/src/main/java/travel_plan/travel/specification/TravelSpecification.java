package travel_plan.travel.specification;

import java.time.LocalDate;

import org.springframework.data.jpa.domain.Specification;

import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import travel_plan.travel.model.Transportation;
import travel_plan.travel.model.Travel;
import travel_plan.travel.model.enums.TransportType;
import travel_plan.travel.model.enums.TravelStatus;

public class TravelSpecification {

    public static Specification<Travel> hasKeyword(String q) {
        return (root, query, cb) -> {

            String pattern = "%" + q.toLowerCase() + "%";

            return cb.or(
                cb.like(cb.lower(root.get("title")), pattern),
                cb.like(cb.lower(root.get("description")), pattern)
            );
        };
    }

    public static Specification<Travel> hasStatus(TravelStatus status) {
        return (root, query, cb) ->
                cb.equal(root.get("status"), status);
    }

    public static Specification<Travel> startsAfterOrOn(LocalDate date) {
        return (root, query, cb) ->
                cb.greaterThanOrEqualTo(root.get("endDate"), date);
    }

    public static Specification<Travel> endsBeforeOrOn(LocalDate date) {
        return (root, query, cb) ->
                cb.lessThanOrEqualTo(root.get("startDate"), date);
    }

  
     public static Specification<Travel> hasTransportType(TransportType type) {
    return (root, query, cb) -> {
        Subquery<Integer> sub = query.subquery(Integer.class);
        Root<Transportation> tr = sub.from(Transportation.class);
        sub.select(cb.literal(1))
           .where(cb.equal(tr.get("travel"), root),
                  cb.equal(tr.get("type"), type));
        return cb.exists(sub);
    };


   
}
}
