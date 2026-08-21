package com.placetopay.payments.application.dto;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * Result of cancelling a payment session by merchant reference.
 *
 * @param id unique session identifier
 * @param requestId PlacetoPay session identifier
 * @param merchantReference business reference
 * @param status updated session status after cancellation
 * @param statusReason PlacetoPay reason code
 * @param statusMessage human-readable status message
 * @param processUrl URL to redirect the payer for checkout
 * @param currency currency code (e.g. USD)
 * @param amount monetary amount
 * @param createdAt date-time when the session was created locally
 * @param updatedAt date-time of the last local update
 */
public record CancelPaymentSessionResult(
    UUID id,
    Long requestId,
    String merchantReference,
    String status,
    String statusReason,
    String statusMessage,
    String processUrl,
    String currency,
    BigDecimal amount,
    OffsetDateTime createdAt,
    OffsetDateTime updatedAt) {}
