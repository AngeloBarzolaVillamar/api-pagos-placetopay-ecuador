package com.placetopay.payments.infrastructure.placetopay.dto;

/**
 * Response from POST /api/instrument/invalidate (invalidate token).
 *
 * <p>Contains only a top-level {@code status} indicating whether the
 * invalidation was approved or failed.
 *
 * @param status invalidation status (APPROVED, FAILED)
 *
 * @see <a href="https://docs.placetopay.dev/en/checkout/api/reference/token#invalidate-token">PlacetoPay Invalidate Token</a>
 */
public record InvalidateResponse(PlacetoPayStatus status) {}
