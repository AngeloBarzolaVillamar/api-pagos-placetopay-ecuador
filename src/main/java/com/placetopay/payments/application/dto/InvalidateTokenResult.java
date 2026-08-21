package com.placetopay.payments.application.dto;

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * Result of invalidating a tokenized payment method.
 *
 * @param subscriptionId    the subscription whose token was invalidated
 * @param token             the token that was invalidated (masked in logs)
 * @param status            invalidation status (APPROVED, FAILED)
 * @param statusReason      reason code from the gateway
 * @param statusMessage     human-readable status message
 * @param statusDate        date-time when the subscription was updated locally (ISO 8601)
 * @param updatedAt         date-time when the subscription was updated locally
 */
public record InvalidateTokenResult(
    UUID subscriptionId,
    String token,
    String status,
    String statusReason,
    String statusMessage,
    String statusDate,
    OffsetDateTime updatedAt) {}
