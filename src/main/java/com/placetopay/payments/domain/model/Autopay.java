package com.placetopay.payments.domain.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.Objects;
import java.util.UUID;

/**
 * Domain model representing an autopay (automated recurring payment).
 *
 * <p>An autopay is created via a PlacetoPay checkout session with {@code type: "autopay"}.
 * The user authorizes automatic charges on their registered payment method according
 * to the configured recurring rules (FIXED, TOTAL_BALANCE, or MINIMUM_BALANCE).
 *
 * <p>Autopays are linked to a {@link PaymentSession} via {@code paymentSessionId}.
 * The {@code autopayId} is the unique identifier assigned by PlacetoPay after the
 * user completes the authorization process.
 *
 * @param id               unique identifier (internal)
 * @param paymentSessionId FK to the session that originated this autopay
 * @param autopayId        PlacetoPay autopay identifier (UUID string)
 * @param siteId           PlacetoPay site identifier
 * @param status           autopay status (APPROVED, REJECTED, PENDING, FAILED)
 * @param statusReason     status reason code from PlacetoPay
 * @param statusMessage    human-readable status message
 * @param statusDate       date-time of the last status update
 * @param reference        merchant reference for this autopay
 * @param description      human-readable description of the autopay
 * @param action           action type (CREATE, EDIT)
 * @param dueDay           day of the month when charges are due (optional)
 * @param recurringType    charging modality (FIXED, TOTAL_BALANCE, MINIMUM_BALANCE)
 * @param periodicity      time unit for frequency (D, W, M, Y)
 * @param interval         multiplier for periodicity (e.g. 2 = every 2 months)
 * @param maxPeriods       maximum number of charge periods (optional)
 * @param startDate        start date of the autopay
 * @param nextPayment      next scheduled charge date
 * @param dueDate          expiration date / upper limit for charges
 * @param notificationUrl  webhook URL for charge notifications
 * @param currency         currency code (e.g. "USD")
 * @param amountTotal      total amount to charge (for FIXED type)
 * @param payerData        raw JSONB payer information
 * @param instrumentData   raw JSONB instrument (token) data
 * @param additionalData   raw JSONB additional fields
 * @param acceptedAt       timestamp when the user accepted the autopay
 * @param rawResponse      raw JSON response from PlacetoPay
 * @param createdAt        record creation timestamp
 *
 * @see <a href="https://docs.placetopay.dev/en/autopay/api/">PlacetoPay AutoPay API</a>
 */
public record Autopay(
    UUID id,
    UUID paymentSessionId,
    String autopayId,
    String siteId,
    String status,
    String statusReason,
    String statusMessage,
    OffsetDateTime statusDate,
    String reference,
    String description,
    String action,
    Integer dueDay,
    String recurringType,
    String periodicity,
    Integer interval,
    Integer maxPeriods,
    LocalDate startDate,
    LocalDate nextPayment,
    LocalDate dueDate,
    String notificationUrl,
    String currency,
    BigDecimal amountTotal,
    String payerData,
    String instrumentData,
    String additionalData,
    OffsetDateTime acceptedAt,
    String rawResponse,
    OffsetDateTime createdAt) {

  /**
   * Compact constructor with validation.
   *
   * @throws NullPointerException if id, paymentSessionId, or status is null
   */
  public Autopay {
    Objects.requireNonNull(id, "id must not be null");
    Objects.requireNonNull(paymentSessionId, "paymentSessionId must not be null");
    Objects.requireNonNull(status, "status must not be null");
  }

  /**
   * Factory method for creating a new autopay from a gateway response.
   *
   * @param paymentSessionId the session that originated this autopay
   * @param autopayId        PlacetoPay autopay identifier
   * @param siteId           PlacetoPay site identifier
   * @param status           autopay status
   * @param statusReason     status reason code
   * @param statusMessage    status message
   * @param statusDate       status date-time
   * @param reference        merchant reference
   * @param description      human-readable description
   * @param action           action type (CREATE, EDIT)
   * @param dueDay           due day of month
   * @param recurringType    charging modality
   * @param periodicity      time unit
   * @param interval         frequency multiplier
   * @param maxPeriods       max charge periods
   * @param startDate        start date
   * @param nextPayment      next charge date
   * @param dueDate          expiration date
   * @param notificationUrl  webhook notification URL
   * @param currency         currency code
   * @param amountTotal      total amount
   * @param payerData        raw payer JSON
   * @param instrumentData   raw instrument JSON
   * @param additionalData   raw additional fields JSON
   * @param acceptedAt       acceptance timestamp
   * @param rawResponse      raw gateway response JSON
   * @return a new Autopay with generated id and current timestamp
   */
  public static Autopay create(
      UUID paymentSessionId,
      String autopayId,
      String siteId,
      String status,
      String statusReason,
      String statusMessage,
      OffsetDateTime statusDate,
      String reference,
      String description,
      String action,
      Integer dueDay,
      String recurringType,
      String periodicity,
      Integer interval,
      Integer maxPeriods,
      LocalDate startDate,
      LocalDate nextPayment,
      LocalDate dueDate,
      String notificationUrl,
      String currency,
      BigDecimal amountTotal,
      String payerData,
      String instrumentData,
      String additionalData,
      OffsetDateTime acceptedAt,
      String rawResponse) {
    return new Autopay(
        UUID.randomUUID(),
        paymentSessionId,
        autopayId,
        siteId,
        status,
        statusReason,
        statusMessage,
        statusDate,
        reference,
        description,
        action,
        dueDay,
        recurringType,
        periodicity,
        interval,
        maxPeriods,
        startDate,
        nextPayment,
        dueDate,
        notificationUrl,
        currency,
        amountTotal,
        payerData,
        instrumentData,
        additionalData,
        acceptedAt,
        rawResponse,
        OffsetDateTime.now());
  }

  /**
   * Creates a copy of this autopay with an updated status.
   *
   * <p>Used when an autopay is cancelled or its status changes. The
   * {@code createdAt} timestamp is preserved from the original.
   *
   * @param newStatus       the new status (e.g. "CANCELLED")
   * @param newStatusReason the new status reason code
   * @param newStatusMessage the new status message
   * @param newStatusDate   the date-time of the status update
   * @return a new Autopay with the updated status
   */
  public Autopay withStatus(
      String newStatus,
      String newStatusReason,
      String newStatusMessage,
      OffsetDateTime newStatusDate) {
    return new Autopay(
        id,
        paymentSessionId,
        autopayId,
        siteId,
        newStatus,
        newStatusReason,
        newStatusMessage,
        newStatusDate,
        reference,
        description,
        action,
        dueDay,
        recurringType,
        periodicity,
        interval,
        maxPeriods,
        startDate,
        nextPayment,
        dueDate,
        notificationUrl,
        currency,
        amountTotal,
        payerData,
        instrumentData,
        additionalData,
        acceptedAt,
        rawResponse,
        createdAt);
  }

  /**
   * Checks if this autopay is in a cancellable status.
   *
   * <p>An autopay can be cancelled only if it is {@code PENDING} (not yet accepted)
   * or {@code APPROVED} (active). Terminal statuses ({@code CANCELLED}, {@code FAILED},
   * {@code REJECTED}) cannot be cancelled again.
   *
   * @return {@code true} if the autopay can be cancelled, {@code false} otherwise
   */
  public boolean isCancellable() {
    return "PENDING".equalsIgnoreCase(status) || "APPROVED".equalsIgnoreCase(status);
  }
}
