package com.placetopay.payments.application.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * Result DTO for a single autopay query.
 *
 * @param id              internal autopay identifier
 * @param paymentSessionId FK to the originating session
 * @param autopayId       PlacetoPay autopay identifier
 * @param status          autopay status
 * @param statusReason    status reason code
 * @param statusMessage   human-readable status message
 * @param statusDate      date-time of last status update
 * @param reference       merchant reference
 * @param description     autopay description
 * @param action          action type (CREATE, EDIT)
 * @param recurringType   charging modality (FIXED, TOTAL_BALANCE, MINIMUM_BALANCE)
 * @param periodicity     time unit (D, W, M, Y)
 * @param interval        frequency multiplier
 * @param maxPeriods      maximum charge periods
 * @param startDate       start date
 * @param nextPayment     next scheduled charge date
 * @param dueDate         expiration date
 * @param currency        currency code
 * @param amountTotal     total amount
 * @param acceptedAt      acceptance timestamp
 * @param createdAt       record creation timestamp
 */
public record QueryAutopayResult(
    UUID id,
    UUID paymentSessionId,
    String autopayId,
    String status,
    String statusReason,
    String statusMessage,
    OffsetDateTime statusDate,
    String reference,
    String description,
    String action,
    String recurringType,
    String periodicity,
    Integer interval,
    Integer maxPeriods,
    LocalDate startDate,
    LocalDate nextPayment,
    LocalDate dueDate,
    String currency,
    BigDecimal amountTotal,
    OffsetDateTime acceptedAt,
    OffsetDateTime createdAt) {}
