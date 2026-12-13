package com.placetopay.payments.infrastructure.persistence;

import com.placetopay.payments.domain.repository.AutopayPort.AutopayQueryFilter;
import jakarta.persistence.criteria.Predicate;
import java.util.ArrayList;
import java.util.List;
import org.springframework.data.jpa.domain.Specification;

/**
 * JPA Specifications for dynamic autopay filtering.
 *
 * <p>Builds a {@link Specification} from an {@link AutopayQueryFilter}, applying
 * only the non-null filter criteria. This avoids null checks in queries and
 * keeps the filtering logic in a single place.
 */
public final class AutopaySpecifications {

  private AutopaySpecifications() {}

  /**
   * Creates a specification from the given filter.
   *
   * @param filter the query filter with optional criteria
   * @return a specification that matches the filter, or null if filter is null/empty
   */
  public static Specification<PaymentAutopayEntity> fromFilter(AutopayQueryFilter filter) {
    if (filter == null) {
      return null;
    }

    return (root, query, criteriaBuilder) -> {
      List<Predicate> predicates = new ArrayList<>();

      if (filter.status() != null && !filter.status().isBlank()) {
        predicates.add(criteriaBuilder.equal(root.get("status"), filter.status()));
      }

      if (filter.reference() != null && !filter.reference().isBlank()) {
        String escaped =
            filter.reference().replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
        predicates.add(criteriaBuilder.like(root.get("reference"), "%" + escaped + "%", '\\'));
      }

      if (filter.dateFrom() != null) {
        predicates.add(
            criteriaBuilder.greaterThanOrEqualTo(
                root.get("createdAt"),
                filter.dateFrom().atStartOfDay().atOffset(java.time.ZoneOffset.UTC)));
      }

      if (filter.dateTo() != null) {
        predicates.add(
            criteriaBuilder.lessThanOrEqualTo(
                root.get("createdAt"),
                filter.dateTo().atTime(23, 59, 59).atOffset(java.time.ZoneOffset.UTC)));
      }

      return criteriaBuilder.and(predicates.toArray(new Predicate[0]));
    };
  }
}
