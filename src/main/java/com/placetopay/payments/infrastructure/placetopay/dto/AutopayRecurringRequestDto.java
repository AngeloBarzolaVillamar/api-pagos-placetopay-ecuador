package com.placetopay.payments.infrastructure.placetopay.dto;

import java.time.LocalDate;

/**
 * Recurring configuration block inside the autopay object for the PlacetoPay AutoPay API.
 *
 * @param type           type of recurring charge: "FIXED", "TOTAL_BALANCE", or "MINIMUM_BALANCE"
 * @param periodicity    periodicity of charges: "D" (daily), "W" (weekly), "M" (monthly), "Y" (yearly)
 * @param interval       interval between charges
 * @param maxPeriods     maximum number of charge periods (optional)
 * @param startDate      date when the autopay starts
 * @param nextPayment    date of the next scheduled charge (optional)
 * @param dueDate        date when the autopay expires (optional)
 * @param notificationUrl URL where PlacetoPay sends autopay notifications
 *
 * @see <a href="https://docs.placetopay.dev/en/autopay/api/session">PlacetoPay AutoPay Session API</a>
 */
public record AutopayRecurringRequestDto(
    String type,
    String periodicity,
    Integer interval,
    Integer maxPeriods,
    LocalDate startDate,
    LocalDate nextPayment,
    LocalDate dueDate,
    String notificationUrl) {}
