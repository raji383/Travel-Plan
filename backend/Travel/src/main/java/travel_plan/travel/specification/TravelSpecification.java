package travel_plan.travel.specification;

import java.time.LocalDate;
import java.math.BigDecimal;
import java.util.Locale;

import org.springframework.data.jpa.domain.Specification;

import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import travel_plan.travel.model.Accommodation;
import travel_plan.travel.model.Activity;
import travel_plan.travel.model.Destination;
import travel_plan.travel.model.Transportation;
import travel_plan.travel.model.Travel;
import travel_plan.travel.model.enums.TransportType;
import travel_plan.travel.model.enums.TravelStatus;

public final class TravelSpecification {

    private static final char LIKE_ESCAPE = '\\';

    private TravelSpecification() {
    }

    public static Specification<Travel> hasKeyword(String keyword) {
        String pattern = toLikePattern(keyword);
        return (root, query, cb) -> cb.or(
                contains(cb, root.get("title"), pattern),
                contains(cb, root.get("description"), pattern),
                destinationMatches(root, query, cb, pattern),
                transportationMatches(root, query, cb, pattern),
                activityMatches(root, query, cb, pattern),
                accommodationMatches(root, query, cb, pattern));
    }

    public static Specification<Travel> hasStatus(TravelStatus status) {
        return (root, query, cb) -> cb.equal(root.get("status"), status);
    }

    /** Returns travels whose date range overlaps the requested start date. */
    public static Specification<Travel> startsAfterOrOn(LocalDate date) {
        return (root, query, cb) -> cb.greaterThanOrEqualTo(root.get("endDate"), date);
    }

    /** Returns travels whose date range overlaps the requested end date. */
    public static Specification<Travel> endsBeforeOrOn(LocalDate date) {
        return (root, query, cb) -> cb.lessThanOrEqualTo(root.get("startDate"), date);
    }

    public static Specification<Travel> hasTransportType(TransportType type) {
        return (root, query, cb) -> {
            Subquery<Integer> subquery = query.subquery(Integer.class);
            Root<Transportation> transportation = subquery.from(Transportation.class);
            subquery.select(cb.literal(1))
                    .where(
                            cb.equal(transportation.get("travel"), root),
                            cb.equal(transportation.get("type"), type));
            return cb.exists(subquery);
        };
    }

    public static Specification<Travel> finalPriceAtLeast(BigDecimal price) {
        return (root, query, cb) -> cb.greaterThanOrEqualTo(finalPrice(root, cb), price);
    }

    public static Specification<Travel> finalPriceAtMost(BigDecimal price) {
        return (root, query, cb) -> cb.lessThanOrEqualTo(finalPrice(root, cb), price);
    }

    private static Expression<BigDecimal> finalPrice(Root<Travel> root, CriteriaBuilder cb) {
        Expression<BigDecimal> discount = cb.toBigDecimal(
                cb.quot(root.<BigDecimal>get("discountPercent"), BigDecimal.valueOf(100)));
        Expression<BigDecimal> factor = cb.diff(cb.literal(BigDecimal.ONE), discount);
        return cb.prod(root.<BigDecimal>get("basePrice"), factor);
    }

    private static Predicate destinationMatches(
            Root<Travel> travel, CriteriaQuery<?> query, CriteriaBuilder cb, String pattern) {
        Subquery<Integer> subquery = query.subquery(Integer.class);
        Root<Destination> destination = subquery.from(Destination.class);
        subquery.select(cb.literal(1))
                .where(
                        cb.equal(destination.get("travel"), travel),
                        cb.or(
                                contains(cb, destination.get("city"), pattern),
                                contains(cb, destination.get("country"), pattern)));
        return cb.exists(subquery);
    }

    private static Predicate transportationMatches(
            Root<Travel> travel, CriteriaQuery<?> query, CriteriaBuilder cb, String pattern) {
        Subquery<Integer> subquery = query.subquery(Integer.class);
        Root<Transportation> transportation = subquery.from(Transportation.class);
        Expression<String> typeName = transportation.get("type").as(String.class);
        subquery.select(cb.literal(1))
                .where(
                        cb.equal(transportation.get("travel"), travel),
                        cb.or(
                                contains(cb, transportation.get("origin"), pattern),
                                contains(cb, transportation.get("destination"), pattern),
                                contains(cb, typeName, pattern)));
        return cb.exists(subquery);
    }

    private static Predicate activityMatches(
            Root<Travel> travel, CriteriaQuery<?> query, CriteriaBuilder cb, String pattern) {
        Subquery<Integer> subquery = query.subquery(Integer.class);
        Root<Activity> activity = subquery.from(Activity.class);
        Join<Activity, Destination> destination = activity.join("destination");
        subquery.select(cb.literal(1))
                .where(
                        cb.equal(destination.get("travel"), travel),
                        cb.or(
                                contains(cb, activity.get("name"), pattern),
                                contains(cb, activity.get("description"), pattern)));
        return cb.exists(subquery);
    }

    private static Predicate accommodationMatches(
            Root<Travel> travel, CriteriaQuery<?> query, CriteriaBuilder cb, String pattern) {
        Subquery<Integer> subquery = query.subquery(Integer.class);
        Root<Accommodation> accommodation = subquery.from(Accommodation.class);
        Join<Accommodation, Destination> destination = accommodation.join("destination");
        subquery.select(cb.literal(1))
                .where(
                        cb.equal(destination.get("travel"), travel),
                        cb.or(
                                contains(cb, accommodation.get("name"), pattern),
                                contains(cb, accommodation.get("address"), pattern)));
        return cb.exists(subquery);
    }

    private static Predicate contains(CriteriaBuilder cb, Expression<String> field, String pattern) {
        return cb.like(cb.lower(field), pattern, LIKE_ESCAPE);
    }

    private static String toLikePattern(String keyword) {
        String escaped = keyword.toLowerCase(Locale.ROOT)
                .replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");
        return "%" + escaped + "%";
    }
}
