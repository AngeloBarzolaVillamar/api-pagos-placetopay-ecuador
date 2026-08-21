package com.placetopay.payments.domain.model;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.Objects;
import java.util.UUID;

/**
 * Domain entity representing an action performed on a payment transaction.
 *
 * <p>Actions include operations like {@code reverse}, {@code checkout}, {@code reauthorization},
 * {@code confirm}, and {@code cancel}. Each action is persisted with its request/response payload
 * for audit and reconciliation purposes.
 *
 * @param id                    unique identifier (UUID)
 * @param paymentTransactionId  reference to the parent PaymentTransaction
 * @param internalReference     PlacetoPay internal transaction reference
 * @param action                action type (reverse, checkout, reauthorization, confirm, cancel)
 * @param amountCurrency        currency code of the action amount (e.g. "USD")
 * @param amountTotal           total amount involved in the action
 * @param status                action status (OK, FAILED, APPROVED, REJECTED, PENDING)
 * @param statusReason          PlacetoPay reason code
 * @param statusMessage         human-readable status message
 * @param statusDate            date-time of the status update
 * @param authorization         authorization code returned by the gateway
 * @param rawRequest            raw JSON request sent to PlacetoPay
 * @param rawResponse           raw JSON response received from PlacetoPay
 * @param createdAt             date-time when the action was created
 */
public record TransactionAction(
    UUID id,
    UUID paymentTransactionId,
    Long internalReference,
    String action,
    String amountCurrency,
    BigDecimal amountTotal,
    String status,
    String statusReason,
    String statusMessage,
    OffsetDateTime statusDate,
    String authorization,
    String rawRequest,
    String rawResponse,
    OffsetDateTime createdAt) {

  /**
   * Compact constructor with validation.
   *
   * @throws NullPointerException if id, paymentTransactionId, internalReference, action, status,
   *     rawRequest, or rawResponse is null
   */
  public TransactionAction {
    Objects.requireNonNull(id, "id must not be null");
    Objects.requireNonNull(paymentTransactionId, "paymentTransactionId must not be null");
    Objects.requireNonNull(internalReference, "internalReference must not be null");
    Objects.requireNonNull(action, "action must not be null");
    Objects.requireNonNull(status, "status must not be null");
    Objects.requireNonNull(rawRequest, "rawRequest must not be null");
    Objects.requireNonNull(rawResponse, "rawResponse must not be null");
  }

  /**
   * Factory method to create a new transaction action from a gateway response.
   *
   * @param paymentTransactionId reference to the parent transaction
   * @param internalReference    PlacetoPay internal reference
   * @param action               action type performed
   * @param amountCurrency       currency code
   * @param amountTotal          total amount
   * @param status               action status
   * @param statusReason         reason code
   * @param statusMessage        status message
   * @param statusDate           status date-time
   * @param authorization        authorization code
   * @param rawRequest           raw JSON request
   * @param rawResponse          raw JSON response
   * @return a new TransactionAction
   */
  public static TransactionAction create(
      UUID paymentTransactionId,
      Long internalReference,
      String action,
      String amountCurrency,
      BigDecimal amountTotal,
      String status,
      String statusReason,
      String statusMessage,
      OffsetDateTime statusDate,
      String authorization,
      String rawRequest,
      String rawResponse) {
    return new TransactionAction(
        UUID.randomUUID(),
        paymentTransactionId,
        internalReference,
        action,
        amountCurrency,
        amountTotal,
        status,
        statusReason,
        statusMessage,
        statusDate,
        authorization,
        rawRequest,
        rawResponse,
        OffsetDateTime.now());
  }
}
