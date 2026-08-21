package com.placetopay.payments.application.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Result of querying a payment session by merchant reference.
 *
 * @param id unique session identifier
 * @param requestId PlacetoPay session identifier
 * @param merchantReference business reference
 * @param status current session status
 * @param statusReason PlacetoPay reason code
 * @param statusMessage human-readable status message
 * @param processUrl URL to redirect the payer for checkout
 * @param currency currency code (e.g. USD)
 * @param amount monetary amount
 * @param createdAt date-time when the session was created locally
 * @param updatedAt date-time of the last local update
 * @param subscriptions list of subscriptions associated with this session (empty if none)
 */
public record GetPaymentSessionResult(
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
    OffsetDateTime updatedAt,
    List<SubscriptionSummary> subscriptions) {

  /**
   * Summary of a subscription associated with a payment session.
   *
   * @param id subscription identifier
   * @param status subscription status (OK, PENDING, REJECTED, FAILED)
   * @param type subscription type (always "token" for tokenized cards)
   * @param token full token string for server-side charges
   * @param subtoken short token for client-side display charges
   * @param franchise franchise code (e.g. "visa")
   * @param franchiseName display name of the franchise (e.g. "Visa")
   * @param lastDigits last 4 digits of the card
   * @param validUntil card expiration date
   */
  public record SubscriptionSummary(
      UUID id,
      String status,
      String type,
      String token,
      String subtoken,
      String franchise,
      String franchiseName,
      String lastDigits,
      LocalDate validUntil) {}
}
