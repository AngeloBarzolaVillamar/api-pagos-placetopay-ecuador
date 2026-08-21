package com.placetopay.payments.infrastructure.placetopay.dto;

import tools.jackson.databind.JsonNode;

/**
 * Response from POST /api/session/{requestId} (query session).
 *
 * @param requestId    PlacetoPay session identifier
 * @param status       current session status
 * @param request      original request echoed back (complex nested object)
 * @param payment      array of payment attempts
 * @param subscription subscription details if applicable
 *
 * @see <a href="https://docs.placetopay.dev/en/checkout/api/reference/session#query-a-session">PlacetoPay Query Session</a>
 */
public record QuerySessionResponse(
    Long requestId,
    PlacetoPayStatus status,
    JsonNode request,
    java.util.List<PaymentInformation> payment,
    SubscriptionResponseDto subscription) {}
