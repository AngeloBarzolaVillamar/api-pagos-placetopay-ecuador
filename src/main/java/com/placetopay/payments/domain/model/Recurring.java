package com.placetopay.payments.domain.model;

import java.time.LocalDate;
import java.util.Objects;

/**
 * Recurring payment configuration for a checkout session.
 *
 * <p>Defines the recurrence pattern that PlacetoPay will use to charge
 * the payer's payment method automatically on a scheduled basis.
 *
 * @param periodicity  recurrence unit: "D" (daily), "W" (weekly), "M" (monthly), "Y" (yearly)
 * @param interval     interval between charges (e.g. 1 = every period, 2 = every other period)
 * @param maxPeriods   maximum number of recurring charges (optional, null = unlimited)
 * @param dueDate      date when the recurring plan expires (optional)
 *
 * @see <a href="https://docs.placetopay.dev/en/checkout/api/reference/session#create-a-session">PlacetoPay Create Session</a>
 */
public record Recurring(
    String periodicity,
    Integer interval,
    Integer maxPeriods,
    LocalDate dueDate) {

  /**
   * Compact constructor with validation.
   *
   * @throws NullPointerException if periodicity or interval is null
   * @throws IllegalArgumentException if periodicity is blank or interval <= 0
   */
  public Recurring {
    Objects.requireNonNull(periodicity, "periodicity must not be null");
    if (periodicity.isBlank()) {
      throw new IllegalArgumentException("periodicity must not be blank");
    }
    Objects.requireNonNull(interval, "interval must not be null");
    if (interval <= 0) {
      throw new IllegalArgumentException("interval must be positive");
    }
  }
}
