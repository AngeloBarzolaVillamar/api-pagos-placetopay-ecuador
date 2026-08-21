package com.placetopay.payments.domain.model;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.Objects;
import java.util.UUID;

/**
 * Domain model representing a token-based collection (charge using a stored token).
 *
 * <p>A token collect is created when a charge is made using a previously tokenized
 * payment method (subscription token) without user interaction. The collect records
 * the request/response from PlacetoPay along with the transaction result.
 *
 * @param id                      unique identifier
 * @param paymentSubscriptionId   FK to the subscription whose token was used
 * @param reference               merchant reference for this collect
 * @param description             human-readable description of the collect
 * @param currency                currency code (e.g. "USD")
 * @param amountTotal             total amount charged
 * @param status                  collect status (APPROVED, PENDING, REJECTED, FAILED)
 * @param statusReason            status reason code from PlacetoPay
 * @param statusMessage           human-readable status message
 * @param statusDate              date-time of the last status update
 * @param internalReference       PlacetoPay internal transaction reference
 * @param authorization           authorization code returned by the gateway
 * @param receipt                 receipt number from the gateway
 * @param franchise               franchise code (e.g. "visa")
 * @param paymentMethod           payment method used (e.g. "card")
 * @param payerData               raw JSONB payer information
 * @param rawRequest              raw JSON request sent to PlacetoPay
 * @param rawResponse             raw JSON response received from PlacetoPay
 * @param createdAt               record creation timestamp
 */
public record TokenCollect(
    UUID id,
    UUID paymentSubscriptionId,
    String reference,
    String description,
    String currency,
    BigDecimal amountTotal,
    String status,
    String statusReason,
    String statusMessage,
    OffsetDateTime statusDate,
    Long internalReference,
    String authorization,
    String receipt,
    String franchise,
    String paymentMethod,
    String payerData,
    String rawRequest,
    String rawResponse,
    OffsetDateTime createdAt) {

  /**
   * Compact constructor with validation.
   *
   * @throws NullPointerException if id, reference, currency, amountTotal, status,
   *     rawRequest, or rawResponse is null
   */
  public TokenCollect {
    Objects.requireNonNull(id, "id must not be null");
    Objects.requireNonNull(reference, "reference must not be null");
    Objects.requireNonNull(currency, "currency must not be null");
    Objects.requireNonNull(amountTotal, "amountTotal must not be null");
    Objects.requireNonNull(status, "status must not be null");
    Objects.requireNonNull(rawRequest, "rawRequest must not be null");
    Objects.requireNonNull(rawResponse, "rawResponse must not be null");
  }

  /**
   * Factory method for creating a new token collect from a gateway response.
   *
   * @param paymentSubscriptionId the subscription whose token was used
   * @param reference             merchant reference for this collect
   * @param description           human-readable description
   * @param currency              currency code
   * @param amountTotal           total amount charged
   * @param status                collect status
   * @param statusReason          status reason code
   * @param statusMessage         status message
   * @param statusDate            status date-time
   * @param internalReference     PlacetoPay internal reference
   * @param authorization         authorization code
   * @param receipt               receipt number
   * @param franchise             franchise code
   * @param paymentMethod         payment method
   * @param payerData             raw payer JSON
   * @param rawRequest            raw JSON request
   * @param rawResponse           raw JSON response
   * @return a new TokenCollect with generated id and current timestamp
   */
  public static TokenCollect create(
      UUID paymentSubscriptionId,
      String reference,
      String description,
      String currency,
      BigDecimal amountTotal,
      String status,
      String statusReason,
      String statusMessage,
      OffsetDateTime statusDate,
      Long internalReference,
      String authorization,
      String receipt,
      String franchise,
      String paymentMethod,
      String payerData,
      String rawRequest,
      String rawResponse) {
    return new TokenCollect(
        UUID.randomUUID(),
        paymentSubscriptionId,
        reference,
        description,
        currency,
        amountTotal,
        status,
        statusReason,
        statusMessage,
        statusDate,
        internalReference,
        authorization,
        receipt,
        franchise,
        paymentMethod,
        payerData,
        rawRequest,
        rawResponse,
        OffsetDateTime.now());
  }
}
