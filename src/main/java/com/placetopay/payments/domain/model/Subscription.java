package com.placetopay.payments.domain.model;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.Objects;
import java.util.UUID;

/**
 * Domain model representing a payment subscription (tokenized payment method).
 *
 * <p>A subscription is created when a user tokenizes their payment method via a
 * PlacetoPay checkout session. The resulting token can be used for future charges
 * without user interaction.
 *
 * <p>Subscriptions are linked to a {@link PaymentSession} via {@code paymentSessionId}.
 * The token and subtoken fields are the key identifiers used for subsequent collect
 * operations.
 *
 * @param id              unique identifier
 * @param paymentSessionId FK to the session that originated this subscription
 * @param status          subscription status (OK, PENDING, REJECTED, FAILED)
 * @param statusReason    status reason code from PlacetoPay
 * @param statusMessage   human-readable status message
 * @param statusDate      date-time of the last status update
 * @param type            subscription type (always "token" for tokenized cards)
 * @param token           full token string for server-side charges
 * @param subtoken        short token for client-side display charges
 * @param franchise       franchise code (e.g. "visa", "PS_VS")
 * @param franchiseName   display name of the franchise (e.g. "Visa")
 * @param issuerName      card issuer name (e.g. "JPMORGAN CHASE BANK, N.A.")
 * @param lastDigits      last 4 digits of the card
 * @param validUntil      card expiration date
 * @param installments    installments configuration (optional)
 * @param instrumentData  raw JSONB instrument data from PlacetoPay response
 * @param createdAt       record creation timestamp
 *
 * @see <a href="https://docs.placetopay.dev/en/checkout/create-session#subscription">PlacetoPay Subscription</a>
 */
public record Subscription(
    UUID id,
    UUID paymentSessionId,
    String status,
    String statusReason,
    String statusMessage,
    OffsetDateTime statusDate,
    String type,
    String token,
    String subtoken,
    String franchise,
    String franchiseName,
    String issuerName,
    String lastDigits,
    LocalDate validUntil,
    Integer installments,
    String instrumentData,
    OffsetDateTime createdAt) {

  /**
   * Compact constructor with validation.
   *
   * @throws NullPointerException if id, paymentSessionId, status, or type is null
   */
  public Subscription {
    Objects.requireNonNull(id, "id must not be null");
    Objects.requireNonNull(paymentSessionId, "paymentSessionId must not be null");
    Objects.requireNonNull(status, "status must not be null");
    Objects.requireNonNull(type, "type must not be null");
  }

  /**
   * Factory method for creating a new subscription from a PlacetoPay query response.
   *
   * @param paymentSessionId the session that originated this subscription
   * @param status           subscription status
   * @param statusReason     status reason code
   * @param statusMessage    status message
   * @param statusDate       status date-time
   * @param type             subscription type ("token")
   * @param token            full token
   * @param subtoken         short subtoken
   * @param franchise        franchise code
   * @param franchiseName    franchise display name
   * @param issuerName       card issuer name
   * @param lastDigits       last 4 digits
   * @param validUntil       card expiration date
   * @param installments     installments (optional)
   * @param instrumentData   raw instrument JSON
   * @return a new Subscription with generated id and current timestamp
   */
  public static Subscription create(
      UUID paymentSessionId,
      String status,
      String statusReason,
      String statusMessage,
      OffsetDateTime statusDate,
      String type,
      String token,
      String subtoken,
      String franchise,
      String franchiseName,
      String issuerName,
      String lastDigits,
      LocalDate validUntil,
      Integer installments,
      String instrumentData) {
    return new Subscription(
        UUID.randomUUID(),
        paymentSessionId,
        status,
        statusReason,
        statusMessage,
        statusDate,
        type,
        token,
        subtoken,
        franchise,
        franchiseName,
        issuerName,
        lastDigits,
        validUntil,
        installments,
        instrumentData,
        OffsetDateTime.now());
  }

  /**
   * Creates a copy of this subscription with an updated status.
   *
   * <p>Used when a token is invalidated — the subscription status changes to
   * "INVALIDATED" with the corresponding reason and message from the gateway.
   * The {@code createdAt} timestamp is preserved from the original.
   *
   * @param newStatus       the new status (e.g. "INVALIDATED")
   * @param newStatusReason the new status reason code
   * @param newStatusMessage the new status message
   * @param newStatusDate   the date-time of the status update
   * @return a new Subscription with the updated status
   */
  public Subscription withStatus(
      String newStatus,
      String newStatusReason,
      String newStatusMessage,
      OffsetDateTime newStatusDate) {
    return new Subscription(
        id,
        paymentSessionId,
        newStatus,
        newStatusReason,
        newStatusMessage,
        newStatusDate,
        type,
        token,
        subtoken,
        franchise,
        franchiseName,
        issuerName,
        lastDigits,
        validUntil,
        installments,
        instrumentData,
        createdAt);
  }
}
