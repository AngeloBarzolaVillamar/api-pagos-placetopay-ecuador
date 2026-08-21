package com.placetopay.payments.infrastructure.placetopay.dto;

import tools.jackson.databind.JsonNode;

/**
 * Response from POST /api/collect (charge using token).
 *
 * <p>Has the same structure as {@link QuerySessionResponse}: a {@code requestId},
 * a top-level {@code status}, the original {@code request} echoed back, an array
 * of {@code payment} attempts, and optional {@code subscription} details.
 *
 * @param requestId    PlacetoPay session/collect identifier
 * @param status       collect status (APPROVED, PENDING, REJECTED, FAILED)
 * @param request      original request echoed back (complex nested object)
 * @param payment      array of payment attempts
 * @param subscription subscription details if applicable (typically null for collect)
 *
 * @see <a href="https://docs.placetopay.dev/en/checkout/api/reference/token#charge-using-token">PlacetoPay Collect</a>
 */
public record CollectResponse(
    Long requestId,
    PlacetoPayStatus status,
    JsonNode request,
    java.util.List<PaymentInformation> payment,
    SubscriptionResponseDto subscription) {}
