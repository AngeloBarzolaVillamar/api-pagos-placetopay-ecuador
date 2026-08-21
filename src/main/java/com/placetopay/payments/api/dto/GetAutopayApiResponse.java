package com.placetopay.payments.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * API response for a single autopay query.
 */
@Schema(name = "GetAutopayResponse", description = "Details of a single autopay")
public record GetAutopayApiResponse(
    @Schema(description = "Internal autopay identifier") UUID id,
    @Schema(description = "Payment session that originated this autopay") UUID paymentSessionId,
    @Schema(description = "PlacetoPay autopay identifier") String autopayId,
    @Schema(description = "Autopay status", example = "PENDING") String status,
    @Schema(description = "Status reason code") String statusReason,
    @Schema(description = "Human-readable status message") String statusMessage,
    @Schema(description = "Date-time of last status update") OffsetDateTime statusDate,
    @Schema(description = "Merchant reference") String reference,
    @Schema(description = "Autopay description") String description,
    @Schema(description = "Action type", example = "CREATE") String action,
    @Schema(description = "Charging modality", example = "FIXED") String recurringType,
    @Schema(description = "Time unit", example = "M") String periodicity,
    @Schema(description = "Frequency multiplier") Integer interval,
    @Schema(description = "Maximum charge periods") Integer maxPeriods,
    @Schema(description = "Start date") LocalDate startDate,
    @Schema(description = "Next scheduled charge date") LocalDate nextPayment,
    @Schema(description = "Expiration date") LocalDate dueDate,
    @Schema(description = "Currency code", example = "USD") String currency,
    @Schema(description = "Total amount") BigDecimal amountTotal,
    @Schema(description = "Acceptance timestamp") OffsetDateTime acceptedAt,
    @Schema(description = "Record creation timestamp") OffsetDateTime createdAt) {}
