package com.placetopay.payments.application.dto;

import java.util.UUID;

/**
 * Result of creating a payment session.
 *
 * @param id unique session identifier
 * @param requestId PlacetoPay session identifier
 * @param merchantReference business reference
 * @param status current session status
 * @param processUrl URL to redirect the payer for checkout
 * @param statusMessage human-readable status message
 */
public record CreatePaymentSessionResult(
    UUID id,
    Long requestId,
    String merchantReference,
    String status,
    String processUrl,
    String statusMessage) {}
