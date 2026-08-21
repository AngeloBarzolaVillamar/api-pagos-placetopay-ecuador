package com.placetopay.payments.api.dto;

import java.util.UUID;

/**
 * Response body for POST /api/v1/payments/sessions.
 *
 * @param id unique session identifier
 * @param requestId PlacetoPay session identifier
 * @param reference business reference
 * @param status current session status
 * @param processUrl URL to redirect the payer for checkout
 * @param statusMessage human-readable status message
 */
public record CreateSessionApiResponse(
    UUID id,
    Long requestId,
    String reference,
    String status,
    String processUrl,
    String statusMessage) {}
