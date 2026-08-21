package com.placetopay.payments.application.dto;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * Summary DTO for an autopay in a paginated list.
 *
 * <p>Contains the essential fields for list display — full details are available
 * via the single-item query endpoint.
 *
 * @param id            internal autopay identifier
 * @param autopayId     PlacetoPay autopay identifier
 * @param status        autopay status
 * @param reference     merchant reference
 * @param recurringType charging modality (FIXED, TOTAL_BALANCE, MINIMUM_BALANCE)
 * @param currency      currency code
 * @param amountTotal   total amount
 * @param createdAt     record creation timestamp
 */
public record AutopaySummaryResult(
    UUID id,
    String autopayId,
    String status,
    String reference,
    String recurringType,
    String currency,
    BigDecimal amountTotal,
    OffsetDateTime createdAt) {}
