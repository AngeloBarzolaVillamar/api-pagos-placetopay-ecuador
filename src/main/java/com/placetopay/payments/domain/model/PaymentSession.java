package com.placetopay.payments.domain.model;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Aggregate root representing a PlacetoPay checkout session.
 *
 * <p>This is the central domain entity for the payment flow. A session is created
 * with PENDING status, transitions to APPROVED/REJECTED/FAILED based on PlacetoPay
 * notifications, and can be cancelled while PENDING.
 *
 * <p>State transitions follow the PlacetoPay lifecycle:
 * <ul>
 *   <li>PENDING → APPROVED (payment approved)
 *   <li>PENDING → REJECTED (payment rejected or cancelled by user/merchant)
 *   <li>PENDING → FAILED (technical error)
 *   <li>APPROVED → REFUNDED (transaction reversed)
 * </ul>
 *
 * @param id               unique identifier (UUID)
 * @param requestId        PlacetoPay session identifier (null until created in PlacetoPay)
 * @param merchantReference unique business reference for the session
 * @param sessionType      type of session (PAYMENT, CHECKIN)
 * @param status           current status of the session
 * @param statusReason     PlacetoPay reason code (e.g. "00", "PC")
 * @param statusMessage    human-readable status message
 * @param statusDate       date-time of the last status update from PlacetoPay
 * @param processUrl       URL to redirect the payer for checkout
 * @param description      payment description shown to the payer
 * @param amount           monetary amount (currency + total)
 * @param allowPartial     whether partial payments are allowed
 * @param subscribe        whether to tokenize the payment method
 * @param subscription     subscription details (optional, null for non-subscription sessions)
 * @param recurring        recurring payment configuration (optional, null for one-time payments)
 * @param dispersion       dispersion (split-payment) entries (optional, null/empty for no dispersion)
 * @param returnUrl        URL to redirect the payer after completing checkout
 * @param cancelUrl        URL to redirect the payer if they cancel (optional)
 * @param ipAddress        IP address of the payer
 * @param userAgent        user agent of the payer's browser
 * @param locale           locale for the checkout page (e.g. "es_EC")
 * @param paymentMethod    payment method used (e.g. "visa") — set after notification
 * @param skipResult       whether to skip the result page
 * @param noBuyerFill      whether to skip pre-filling buyer data
 * @param expirationAt     date-time when the session expires
 * @param buyer            buyer information (optional)
 * @param payer            payer information (optional)
 * @param transactions     list of payment attempts within this session
 * @param createdAt        date-time when the session was created locally
 * @param updatedAt        date-time of the last local update
 */
public record PaymentSession(
    UUID id,
    Long requestId,
    String merchantReference,
    SessionType sessionType,
    PaymentStatus status,
    String statusReason,
    String statusMessage,
    OffsetDateTime statusDate,
    String processUrl,
    String description,
    Money amount,
    boolean allowPartial,
    boolean subscribe,
    SubscriptionDetails subscription,
    Recurring recurring,
    List<Dispersion> dispersion,
    String returnUrl,
    String cancelUrl,
    String ipAddress,
    String userAgent,
    String locale,
    String paymentMethod,
    boolean skipResult,
    boolean noBuyerFill,
    OffsetDateTime expirationAt,
    Person buyer,
    Person payer,
    List<Transaction> transactions,
    OffsetDateTime createdAt,
    OffsetDateTime updatedAt) {

  /**
   * Compact constructor with validation.
   *
   * @throws NullPointerException if id, merchantReference, sessionType, status, amount,
   *     returnUrl, ipAddress, userAgent, or expirationAt is null
   * @throws IllegalArgumentException if merchantReference is blank or exceeds 64 chars
   */
  public PaymentSession {
    Objects.requireNonNull(id, "id must not be null");
    Objects.requireNonNull(merchantReference, "merchantReference must not be null");
    if (merchantReference.isBlank()) {
      throw new IllegalArgumentException("merchantReference must not be blank");
    }
    if (merchantReference.length() > 64) {
      throw new IllegalArgumentException("merchantReference must not exceed 64 characters");
    }
    Objects.requireNonNull(sessionType, "sessionType must not be null");
    Objects.requireNonNull(status, "status must not be null");
    Objects.requireNonNull(amount, "amount must not be null");
    Objects.requireNonNull(returnUrl, "returnUrl must not be null");
    if (returnUrl.isBlank()) {
      throw new IllegalArgumentException("returnUrl must not be blank");
    }
    Objects.requireNonNull(ipAddress, "ipAddress must not be null");
    if (ipAddress.isBlank()) {
      throw new IllegalArgumentException("ipAddress must not be blank");
    }
    Objects.requireNonNull(userAgent, "userAgent must not be null");
    if (userAgent.isBlank()) {
      throw new IllegalArgumentException("userAgent must not be blank");
    }
    Objects.requireNonNull(expirationAt, "expirationAt must not be null");
    transactions = transactions == null ? List.of() : List.copyOf(transactions);
    dispersion = dispersion == null ? List.of() : List.copyOf(dispersion);
  }

  /**
   * Factory method to create a new PENDING payment session.
   *
   * <p>Delegates to {@link #create(String, Money, String, boolean, Recurring, List, String,
   * String, String, String, String, OffsetDateTime, SessionType)} with
   * {@link SessionType#PAYMENT}.
   *
   * @param merchantReference unique business reference
   * @param amount            monetary amount (currency + total)
   * @param description       payment description
   * @param returnUrl         URL to redirect after checkout
   * @param cancelUrl         URL to redirect if payer cancels (optional, may be null)
   * @param ipAddress         payer's IP address
   * @param userAgent         payer's user agent
   * @param locale            locale for the checkout page (optional, may be null)
   * @param expirationAt      session expiration date-time
   * @return a new PaymentSession with PENDING status
   */
  public static PaymentSession create(
      String merchantReference,
      Money amount,
      String description,
      boolean allowPartial,
      Recurring recurring,
      List<Dispersion> dispersion,
      String returnUrl,
      String cancelUrl,
      String ipAddress,
      String userAgent,
      String locale,
      OffsetDateTime expirationAt) {
    return create(
        merchantReference,
        amount,
        description,
        allowPartial,
        null,
        recurring,
        dispersion,
        returnUrl,
        cancelUrl,
        ipAddress,
        userAgent,
        locale,
        expirationAt,
        SessionType.PAYMENT);
  }

  /**
   * Factory method to create a new PENDING session with an explicit session type
   * but without subscription details.
   *
   * <p>Delegates to the full factory with {@code null} subscription.
   *
   * @param sessionType type of session (PAYMENT or CHECKIN)
   * @return a new PaymentSession with PENDING status and the specified type
   */
  public static PaymentSession create(
      String merchantReference,
      Money amount,
      String description,
      boolean allowPartial,
      Recurring recurring,
      List<Dispersion> dispersion,
      String returnUrl,
      String cancelUrl,
      String ipAddress,
      String userAgent,
      String locale,
      OffsetDateTime expirationAt,
      SessionType sessionType) {
    return create(
        merchantReference,
        amount,
        description,
        allowPartial,
        null,
        recurring,
        dispersion,
        returnUrl,
        cancelUrl,
        ipAddress,
        userAgent,
        locale,
        expirationAt,
        sessionType);
  }

  /**
   * Factory method to create a new PENDING subscription session.
   *
   * <p>A subscription session tokenizes the payer's payment method for future
   * charges without user interaction.
   *
   * @param subscription  subscription details (reference + description)
   * @return a new PaymentSession with PENDING status and subscription set
   */
  public static PaymentSession createSubscription(
      String merchantReference,
      Money amount,
      String description,
      SubscriptionDetails subscription,
      String returnUrl,
      String cancelUrl,
      String ipAddress,
      String userAgent,
      String locale,
      OffsetDateTime expirationAt) {
    return create(
        merchantReference,
        amount,
        description,
        false,
        subscription,
        null,
        null,
        returnUrl,
        cancelUrl,
        ipAddress,
        userAgent,
        locale,
        expirationAt,
        SessionType.PAYMENT);
  }

  /**
   * Factory method to create a new PENDING session with an explicit session type.
   *
   * <p>Delegates to the full factory with {@code subscribe = false}.
   *
   * @param sessionType type of session (PAYMENT or CHECKIN)
   * @return a new PaymentSession with PENDING status and the specified type
   */
  public static PaymentSession create(
      String merchantReference,
      Money amount,
      String description,
      boolean allowPartial,
      SubscriptionDetails subscription,
      Recurring recurring,
      List<Dispersion> dispersion,
      String returnUrl,
      String cancelUrl,
      String ipAddress,
      String userAgent,
      String locale,
      OffsetDateTime expirationAt,
      SessionType sessionType) {
    return create(
        merchantReference,
        amount,
        description,
        allowPartial,
        false,
        subscription,
        recurring,
        dispersion,
        returnUrl,
        cancelUrl,
        ipAddress,
        userAgent,
        locale,
        expirationAt,
        sessionType);
  }

  /**
   * Full factory method to create a new PENDING session with subscribe flag.
   *
   * <p>When {@code subscribe} is {@code true}, the payment method is tokenized
   * for future charges in addition to processing the payment. This is the
   * payment + subscription scenario (payment.subscribe: true in PlacetoPay API).
   *
   * @param subscribe whether to tokenize the payment method for future charges
   * @param sessionType type of session (PAYMENT or CHECKIN)
   * @return a new PaymentSession with PENDING status and the specified type
   */
  public static PaymentSession create(
      String merchantReference,
      Money amount,
      String description,
      boolean allowPartial,
      boolean subscribe,
      SubscriptionDetails subscription,
      Recurring recurring,
      List<Dispersion> dispersion,
      String returnUrl,
      String cancelUrl,
      String ipAddress,
      String userAgent,
      String locale,
      OffsetDateTime expirationAt,
      SessionType sessionType) {
    OffsetDateTime now = OffsetDateTime.now();
    return new PaymentSession(
        UUID.randomUUID(),
        null,
        merchantReference,
        sessionType,
        PaymentStatus.PENDING,
        null,
        null,
        null,
        null,
        description,
        amount,
        allowPartial,
        subscribe,
        subscription,
        recurring,
        dispersion,
        returnUrl,
        cancelUrl,
        ipAddress,
        userAgent,
        locale,
        null,
        false,
        false,
        expirationAt,
        null,
        null,
        List.of(),
        now,
        now);
  }

  /**
   * Returns a copy of this session with the PlacetoPay response data set.
   *
   * @param requestId  PlacetoPay session identifier
   * @param processUrl URL to redirect the payer
   * @return a new PaymentSession with the response data
   */
  public PaymentSession withPlacetoPayResponse(Long requestId, String processUrl) {
    return new PaymentSession(
        id,
        requestId,
        merchantReference,
        sessionType,
        status,
        statusReason,
        statusMessage,
        statusDate,
        processUrl,
        description,
        amount,
        allowPartial,
        subscribe,
        subscription,
        recurring,
        dispersion,
        returnUrl,
        cancelUrl,
        ipAddress,
        userAgent,
        locale,
        paymentMethod,
        skipResult,
        noBuyerFill,
        expirationAt,
        buyer,
        payer,
        transactions,
        createdAt,
        OffsetDateTime.now());
  }

  /**
   * Returns a copy of this session with an updated status from a PlacetoPay notification.
   *
   * @param newStatus    the new status
   * @param reason       PlacetoPay reason code
   * @param message      human-readable message
   * @param statusDate   date-time of the status update
   * @param paymentMethod payment method used (if available)
   * @return a new PaymentSession with the updated status
   */
  public PaymentSession withStatus(
      PaymentStatus newStatus,
      String reason,
      String message,
      OffsetDateTime statusDate,
      String paymentMethod) {
    return new PaymentSession(
        id,
        requestId,
        merchantReference,
        sessionType,
        newStatus,
        reason,
        message,
        statusDate,
        processUrl,
        description,
        amount,
        allowPartial,
        subscribe,
        subscription,
        recurring,
        dispersion,
        returnUrl,
        cancelUrl,
        ipAddress,
        userAgent,
        locale,
        paymentMethod != null ? paymentMethod : this.paymentMethod,
        skipResult,
        noBuyerFill,
        expirationAt,
        buyer,
        payer,
        transactions,
        createdAt,
        OffsetDateTime.now());
  }

  /**
   * Returns a copy of this session with an additional transaction.
   *
   * @param transaction the transaction to add
   * @return a new PaymentSession with the transaction appended
   */
  public PaymentSession withTransaction(Transaction transaction) {
    Objects.requireNonNull(transaction, "transaction must not be null");
    List<Transaction> newTransactions = new java.util.ArrayList<>(transactions);
    newTransactions.add(transaction);
    return new PaymentSession(
        id,
        requestId,
        merchantReference,
        sessionType,
        status,
        statusReason,
        statusMessage,
        statusDate,
        processUrl,
        description,
        amount,
        allowPartial,
        subscribe,
        subscription,
        recurring,
        dispersion,
        returnUrl,
        cancelUrl,
        ipAddress,
        userAgent,
        locale,
        paymentMethod,
        skipResult,
        noBuyerFill,
        expirationAt,
        buyer,
        payer,
        List.copyOf(newTransactions),
        createdAt,
        OffsetDateTime.now());
  }

  /**
   * Checks if this session is still pending (can be cancelled or queried).
   *
   * @return {@code true} if status is PENDING
   */
  public boolean isPending() {
    return status == PaymentStatus.PENDING;
  }

  /**
   * Checks if this session has been approved.
   *
   * @return {@code true} if status is APPROVED
   */
  public boolean isApproved() {
    return status == PaymentStatus.APPROVED;
  }
}
