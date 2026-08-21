package com.placetopay.payments.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * Summary of an autopay in a paginated list response.
 */
@Schema(name = "AutopaySummary", description = "Summary of an autopay in a list")
public record AutopaySummaryResponse(
    @Schema(description = "Internal autopay identifier") UUID id,
    @Schema(description = "PlacetoPay autopay identifier") String autopayId,
    @Schema(description = "Autopay status", example = "PENDING") String status,
    @Schema(description = "Merchant reference") String reference,
    @Schema(description = "Charging modality", example = "FIXED") String recurringType,
    @Schema(description = "Currency code", example = "USD") String currency,
    @Schema(description = "Total amount") BigDecimal amountTotal,
    @Schema(description = "Record creation timestamp") OffsetDateTime createdAt) {}
