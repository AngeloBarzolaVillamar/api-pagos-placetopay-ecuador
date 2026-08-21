package com.placetopay.payments.domain.model;

/**
 * Status of a payment session or transaction.
 *
 * <p>Values match the PlacetoPay API status codes:
 * <ul>
 *   <li>{@code PENDING} — session created, awaiting payer action
 *   <li>{@code APPROVED} — payment approved
 *   <li>{@code REJECTED} — payment rejected by the gateway or payer
 *   <li>{@code FAILED} — technical failure
 *   <li>{@code REFUNDED} — transaction reversed/refunded
 * </ul>
 *
 * @see <a href="https://docs.placetopay.dev/en/checkout/api/reference/session">PlacetoPay Session API</a>
 */
public enum PaymentStatus {
  PENDING,
  APPROVED,
  REJECTED,
  FAILED,
  REFUNDED;

  /**
   * Parses a PlacetoPay API status string into a PaymentStatus.
   *
   * <p>The PlacetoPay query session response returns status strings that match
   * the enum names directly (PENDING, APPROVED, REJECTED, FAILED). "OK" is
   * only used in create-session responses and does not represent a session status.
   *
   * <p>Returns {@code null} for unrecognized values to be defensive against
   * future PlacetoPay API changes. Callers should handle null by treating
   * it as "no status change".
   *
   * @param value the API status string
   * @return the corresponding PaymentStatus, or {@code null} if the value is
   *     null/blank/unrecognized
   */
  public static PaymentStatus fromApiValue(String value) {
    if (value == null || value.isBlank()) {
      return null;
    }
    try {
      return PaymentStatus.valueOf(value.toUpperCase());
    } catch (IllegalArgumentException e) {
      return null;
    }
  }
}
