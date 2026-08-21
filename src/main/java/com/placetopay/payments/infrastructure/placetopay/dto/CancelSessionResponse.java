package com.placetopay.payments.infrastructure.placetopay.dto;

/**
 * Response from POST /api/session/{requestId}/cancel (cancel session).
 *
 * @param status  status of the cancel operation
 * @param session updated session information after cancellation
 *
 * @see <a href="https://docs.placetopay.dev/en/checkout/api/reference/session#cancel-a-session">PlacetoPay Cancel Session</a>
 */
public record CancelSessionResponse(PlacetoPayStatus status, QuerySessionResponse session) {}
