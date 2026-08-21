package com.placetopay.payments.api;

import com.placetopay.payments.application.dto.TransactionActionResult;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * Response body for transaction action endpoints.
 *
 * @param id unique identifier of the persisted action
 * @param paymentTransactionId local payment transaction identifier
 * @param internalReference PlacetoPay internal transaction reference
 * @param action the action performed
 * @param status status returned by the gateway
 * @param statusReason reason code from the gateway
 * @param statusMessage human-readable status message
 * @param statusDate date-time of the status
 * @param authorization authorization code, or null
 * @param amountCurrency currency code, or null
 * @param amountTotal total amount, or null
 * @param createdAt date-time when the action was persisted
 */
public record TransactionActionResponse(
    UUID id,
    UUID paymentTransactionId,
    Long internalReference,
    String action,
    String status,
    String statusReason,
    String statusMessage,
    OffsetDateTime statusDate,
    String authorization,
    String amountCurrency,
    BigDecimal amountTotal,
    OffsetDateTime createdAt) {

  /**
   * Converts a domain result to an API response.
   *
   * @param result the application-layer result
   * @return the API response
   */
  public static TransactionActionResponse from(TransactionActionResult result) {
    return new TransactionActionResponse(
        result.id(),
        result.paymentTransactionId(),
        result.internalReference(),
        result.action(),
        result.status(),
        result.statusReason(),
        result.statusMessage(),
        result.statusDate(),
        result.authorization(),
        result.amountCurrency(),
        result.amountTotal(),
        result.createdAt());
  }
}
