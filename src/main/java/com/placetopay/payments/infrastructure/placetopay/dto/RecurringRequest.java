package com.placetopay.payments.infrastructure.placetopay.dto;

import java.time.LocalDate;

/**
 * Recurring payment configuration for the PlacetoPay API.
 *
 * @param periodicity  recurrence unit: "D" (daily), "W" (weekly), "M" (monthly), "Y" (yearly)
 * @param interval     interval between charges
 * @param maxPeriods   maximum number of recurring charges (optional)
 * @param dueDate      date when the recurring plan expires (optional)
 *
 * @see <a href="https://docs.placetopay.dev/en/checkout/api/reference/session#create-a-session">PlacetoPay Create Session</a>
 */
public record RecurringRequest(
    String periodicity,
    Integer interval,
    Integer maxPeriods,
    LocalDate dueDate) {}
