package com.placetopay.payments.domain.model;

import java.time.LocalDate;
import java.util.Objects;

/**
 * Value object representing the recurring configuration for an autopay.
 *
 * <p>Maps to the {@code recurring} block inside the {@code autopay} object
 * in the PlacetoPay AutoPay API create session request.
 *
 * @param recurringType  type of recurring charge: {@code "FIXED"}, {@code "TOTAL_BALANCE"}, or {@code "MINIMUM_BALANCE"}
 * @param periodicity    periodicity of charges: {@code "D"} (daily), {@code "W"} (weekly), {@code "M"} (monthly), {@code "Y"} (yearly)
 * @param interval       interval between charges (e.g. 1 = every period, 2 = every other period)
 * @param maxPeriods     maximum number of charge periods (optional, null for unlimited)
 * @param startDate      date when the autopay starts
 * @param nextPayment    date of the next scheduled charge (optional)
 * @param dueDate        date when the autopay expires (optional)
 * @param notificationUrl URL where PlacetoPay sends autopay notifications
 *
 * @see <a href="https://docs.placetopay.dev/en/autopay/api/session">PlacetoPay AutoPay Session API</a>
 */
public record AutopayRecurringConfig(
    String recurringType,
    String periodicity,
    Integer interval,
    Integer maxPeriods,
    LocalDate startDate,
    LocalDate nextPayment,
    LocalDate dueDate,
    String notificationUrl) {

  public AutopayRecurringConfig {
    Objects.requireNonNull(recurringType, "recurringType must not be null");
    Objects.requireNonNull(periodicity, "periodicity must not be null");
    Objects.requireNonNull(startDate, "startDate must not be null");
    if (recurringType.isBlank()) {
      throw new IllegalArgumentException("recurringType must not be blank");
    }
    if (periodicity.isBlank()) {
      throw new IllegalArgumentException("periodicity must not be blank");
    }
  }
}
