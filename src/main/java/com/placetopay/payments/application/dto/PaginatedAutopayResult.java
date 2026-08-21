package com.placetopay.payments.application.dto;

import java.util.List;

/**
 * Paginated result for autopay list queries.
 *
 * @param content       the list of autopay summaries on the current page
 * @param page          current page number (0-based)
 * @param size          page size
 * @param totalElements total number of elements matching the query
 * @param totalPages    total number of pages
 */
public record PaginatedAutopayResult(
    List<AutopaySummaryResult> content,
    int page,
    int size,
    long totalElements,
    int totalPages) {}
