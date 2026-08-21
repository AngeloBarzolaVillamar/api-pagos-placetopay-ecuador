package com.placetopay.payments.domain.model;

import java.time.OffsetDateTime;
import java.util.Objects;
import java.util.UUID;

/**
 * Entity representing a payment transaction within a PaymentSession aggregate.
 *
 * <p>Each payment attempt by the payer generates a transaction. A session can have
 * multiple transactions (e.g. partial payments or multiple attempts). The successful
 * transaction has {@code status = APPROVED}.
 *
 * <p>Maps to the PlacetoPay {@code payment[]} array in query session responses.
 *
 * @param id                  unique identifier (UUID)
 * @param paymentSessionId    reference to the parent PaymentSession
 * @param internalReference   PlacetoPay internal transaction reference
 * @param reference           merchant reference
 * @param status              transaction status
 * @param statusReason        PlacetoPay reason code
 * @param statusMessage       human-readable status message
 * @param statusDate          date-time of the status update
 * @param paymentMethod       payment method used (e.g. "visa")
 * @param paymentMethodName   display name of the payment method
 * @param issuerName          card issuer name
 * @param franchise           franchise code (e.g. "PS_VS")
 * @param authorizationCode   authorization code
 * @param receipt             receipt number
 * @param refunded            whether the transaction was refunded
 * @param amount              amount details with currency conversion
 * @param createdAt           date-time when the transaction was created
 *
 * @see <a href="https://docs.placetopay.dev/en/checkout/api/reference/session#query-a-session">PlacetoPay Query Session</a>
 */
public record Transaction(
    UUID id,
    UUID paymentSessionId,
    Long internalReference,
    String reference,
    PaymentStatus status,
    String statusReason,
    String statusMessage,
    OffsetDateTime statusDate,
    String paymentMethod,
    String paymentMethodName,
    String issuerName,
    String franchise,
    String authorizationCode,
    String receipt,
    boolean refunded,
    Amount amount,
    OffsetDateTime createdAt) {

  /**
   * Compact constructor with validation.
   *
   * @throws NullPointerException if id, paymentSessionId, status, or amount is null
   */
  public Transaction {
    Objects.requireNonNull(id, "id must not be null");
    Objects.requireNonNull(paymentSessionId, "paymentSessionId must not be null");
    Objects.requireNonNull(status, "status must not be null");
    Objects.requireNonNull(amount, "amount must not be null");
  }

  /**
   * Factory method to create a new transaction from a PlacetoPay notification.
   *
   * @param paymentSessionId  reference to the parent session
   * @param internalReference PlacetoPay internal reference
   * @param reference         merchant reference
   * @param status            transaction status
   * @param statusReason      reason code
   * @param statusMessage     status message
   * @param statusDate        status date-time
   * @param paymentMethod     payment method
   * @param paymentMethodName payment method display name
   * @param issuerName        card issuer
   * @param franchise         franchise code
   * @param authorizationCode authorization code
   * @param receipt           receipt number
   * @param refunded          refunded flag
   * @param amount            amount details
   * @return a new Transaction
   */
  public static Transaction fromNotification(
      UUID paymentSessionId,
      Long internalReference,
      String reference,
      PaymentStatus status,
      String statusReason,
      String statusMessage,
      OffsetDateTime statusDate,
      String paymentMethod,
      String paymentMethodName,
      String issuerName,
      String franchise,
      String authorizationCode,
      String receipt,
      boolean refunded,
      Amount amount) {
    return new Transaction(
        UUID.randomUUID(),
        paymentSessionId,
        internalReference,
        reference,
        status,
        statusReason,
        statusMessage,
        statusDate,
        paymentMethod,
        paymentMethodName,
        issuerName,
        franchise,
        authorizationCode,
        receipt,
        refunded,
        amount,
        OffsetDateTime.now());
  }
}
