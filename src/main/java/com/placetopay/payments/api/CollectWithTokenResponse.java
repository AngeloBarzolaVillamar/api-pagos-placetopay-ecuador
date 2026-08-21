package com.placetopay.payments.api;

import com.placetopay.payments.application.dto.CollectWithTokenResult;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * Response body for POST /api/v1/payments/collect.
 *
 * @param id                 unique identifier of the persisted TokenCollect record
 * @param paymentSubscriptionId the subscription whose token was used
 * @param requestId          PlacetoPay collect/session identifier
 * @param reference          merchant reference for this collect
 * @param status             collect status (APPROVED, PENDING, REJECTED, FAILED)
 * @param statusReason       reason code from the gateway
 * @param statusMessage      human-readable status message
 * @param statusDate         date-time of the status from the gateway
 * @param internalReference  PlacetoPay internal transaction reference
 * @param authorization      authorization code from the gateway, or null
 * @param receipt            receipt number from the gateway, or null
 * @param franchise          franchise code (e.g. "visa"), or null
 * @param paymentMethod      payment method used (e.g. "card"), or null
 * @param currency           currency code of the charge
 * @param amount             total amount charged
 * @param createdAt          date-time when the collect was persisted locally
 */
public record CollectWithTokenResponse(
    UUID id,
    UUID paymentSubscriptionId,
    Long requestId,
    String reference,
    String status,
    String statusReason,
    String statusMessage,
    OffsetDateTime statusDate,
    Long internalReference,
    String authorization,
    String receipt,
    String franchise,
    String paymentMethod,
    String currency,
    BigDecimal amount,
    OffsetDateTime createdAt) {

  /**
   * Converts an application-layer result to an API response.
   *
   * @param result the application result
   * @return the API response
   */
  public static CollectWithTokenResponse from(CollectWithTokenResult result) {
    return new CollectWithTokenResponse(
        result.id(),
        result.paymentSubscriptionId(),
        result.requestId(),
        result.reference(),
        result.status(),
        result.statusReason(),
        result.statusMessage(),
        result.statusDate(),
        result.internalReference(),
        result.authorization(),
        result.receipt(),
        result.franchise(),
        result.paymentMethod(),
        result.currency(),
        result.amountTotal(),
        result.createdAt());
  }
}
