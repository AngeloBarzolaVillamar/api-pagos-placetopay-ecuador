package com.placetopay.payments.infrastructure.placetopay.dto;

/**
 * Response from POST /api/session (create session).
 *
 * @param status     status of the request
 * @param requestId  PlacetoPay session identifier
 * @param processUrl URL to redirect the payer for checkout
 *
 * @see <a href="https://docs.placetopay.dev/en/checkout/api/reference/session#create-a-session">PlacetoPay Create Session</a>
 */
public record CreateSessionResponse(PlacetoPayStatus status, Long requestId, String processUrl) {}
