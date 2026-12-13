package com.placetopay.payments.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/**
 * Paginated response for autopay list queries.
 */
@Schema(name = "PaginatedAutopayResponse", description = "Paginated list of autopays")
public record PaginatedAutopayResponse(
    @Schema(description = "Autopay summaries on the current page")
        List<AutopaySummaryResponse> content,
    @Schema(description = "Current page number (0-based)", example = "0") int page,
    @Schema(description = "Page size", example = "20") int size,
    @Schema(description = "Total number of elements matching the query", example = "42")
        long totalElements,
    @Schema(description = "Total number of pages", example = "3") int totalPages) {}
