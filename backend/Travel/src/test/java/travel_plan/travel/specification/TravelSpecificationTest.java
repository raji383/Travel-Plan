package travel_plan.travel.specification;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.ArgumentMatchers.isNull;

import java.time.LocalDate;

import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import org.junit.jupiter.api.Test;

import travel_plan.travel.model.Transportation;
import travel_plan.travel.model.Travel;
import travel_plan.travel.model.enums.TransportType;
import travel_plan.travel.model.enums.TravelStatus;

class TravelSpecificationTest {

    @Test
    void buildsPredicatesForKeywordStatusAndDateRange() {
        @SuppressWarnings("unchecked")
        Root<Travel> root = mock(Root.class);
        CriteriaQuery<?> query = mock(CriteriaQuery.class);
        CriteriaBuilder criteriaBuilder = mock(CriteriaBuilder.class);

        TravelSpecification.hasKeyword("Coast").toPredicate(root, query, criteriaBuilder);
        verify(root).get("title");
        verify(root).get("description");
        verify(criteriaBuilder).or(isNull(), isNull());

        TravelSpecification.hasStatus(TravelStatus.PUBLISHED).toPredicate(root, query, criteriaBuilder);
        verify(criteriaBuilder).equal(root.get("status"), TravelStatus.PUBLISHED);

        LocalDate date = LocalDate.of(2026, 1, 1);
        TravelSpecification.startsAfterOrOn(date).toPredicate(root, query, criteriaBuilder);
        verify(criteriaBuilder).greaterThanOrEqualTo(root.get("endDate"), date);

        TravelSpecification.endsBeforeOrOn(date).toPredicate(root, query, criteriaBuilder);
        verify(criteriaBuilder).lessThanOrEqualTo(root.get("startDate"), date);
    }

    @Test
    void buildsAnExistsSubqueryForTransportType() {
        @SuppressWarnings("unchecked")
        Root<Travel> root = mock(Root.class);
        @SuppressWarnings("unchecked")
        CriteriaQuery<Travel> query = mock(CriteriaQuery.class);
        @SuppressWarnings("unchecked")
        Subquery<Integer> subquery = mock(Subquery.class);
        @SuppressWarnings("unchecked")
        Root<Transportation> transportation = mock(Root.class);
        CriteriaBuilder criteriaBuilder = mock(CriteriaBuilder.class);

        when(query.subquery(Integer.class)).thenReturn(subquery);
        when(subquery.from(Transportation.class)).thenReturn(transportation);
        when(subquery.select(org.mockito.ArgumentMatchers.any())).thenReturn(subquery);

        TravelSpecification.hasTransportType(TransportType.FLIGHT).toPredicate(root, query, criteriaBuilder);

        verify(subquery).select(criteriaBuilder.literal(1));
        verify(subquery).where(isNull(), isNull());
        verify(criteriaBuilder).exists(subquery);
    }
}
