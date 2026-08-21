package com.placetopay.payments.domain.model;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * Value object representing a monetary amount with currency.
 *
 * <p>Maps to the PlacetoPay {@code amount} structure in create session requests:
 * {@code { "currency": "USD", "total": 1000 }}.
 *
 * @param currency ISO 4217 currency code (e.g. "USD", "COP", "EUR")
 * @param total    total amount to charge
 */
public record Money(String currency, BigDecimal total) {

  /**
   * Compact constructor with validation.
   *
   * @throws IllegalArgumentException if currency is null/blank or not 3 letters,
   *     or if total is null or negative
   */
  public Money {
    Objects.requireNonNull(currency, "currency must not be null");
    if (currency.isBlank()) {
      throw new IllegalArgumentException("currency must not be blank");
    }
    if (currency.length() != 3) {
      throw new IllegalArgumentException("currency must be a 3-letter ISO 4217 code");
    }
    Objects.requireNonNull(total, "total must not be null");
    if (total.signum() < 0) {
      throw new IllegalArgumentException("total must not be negative");
    }
  }
}
