package com.placetopay.payments.domain.model;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * Value object representing the amount details of a payment transaction.
 *
 * <p>Maps to the {@code amount} structure in PlacetoPay query session payment responses,
 * which includes currency conversion information:
 * {@code { "from": { "currency": "COP", "total": 10000 }, "to": {...}, "factor": 1 }}.
 *
 * <p>For the simpler create-session amount (just currency + total), use {@link Money}.
 *
 * @param from   source currency and total
 * @param to     target currency and total (after conversion)
 * @param factor conversion factor applied
 *
 * @see <a href="https://docs.placetopay.dev/en/checkout/api/reference/session#query-a-session">PlacetoPay Query Session</a>
 */
public record Amount(Money from, Money to, BigDecimal factor) {

  /**
   * Compact constructor with validation.
   *
   * @throws NullPointerException if from or to is null
   */
  public Amount {
    Objects.requireNonNull(from, "from must not be null");
    Objects.requireNonNull(to, "to must not be null");
  }
}
