package com.placetopay.payments.domain.model;

/**
 * Type of PlacetoPay checkout session.
 *
 * <p>Maps to the {@code type} field in the PlacetoPay create session request:
 * <ul>
 *   <li>{@code PAYMENT} — standard payment (default, no explicit type sent)
 *   <li>{@code CHECKIN} — preauthorization (API value: {@code "checkin"})
 *   <li>{@code AUTOPAY} — autopay session (API value: {@code "autopay"})
 * </ul>
 *
 * @see <a href="https://docs.placetopay.dev/en/checkout/create-session">PlacetoPay Create Session</a>
 * @see <a href="https://docs.placetopay.dev/en/autopay/api/session">PlacetoPay AutoPay Session</a>
 */
public enum SessionType {
  PAYMENT,
  CHECKIN,
  AUTOPAY;

  /**
   * Returns the API string value for this session type.
   *
   * @return {@code "checkin"} for CHECKIN, {@code "autopay"} for AUTOPAY, {@code null} for PAYMENT (default)
   */
  public String apiValue() {
    return switch (this) {
      case CHECKIN -> "checkin";
      case AUTOPAY -> "autopay";
      case PAYMENT -> null;
    };
  }

  /**
   * Parses a PlacetoPay API type string into a SessionType.
   *
   * @param value the API string ({@code "checkin"}, {@code "autopay"}, or {@code null}/empty for payment)
   * @return the corresponding SessionType
   */
  public static SessionType fromApiValue(String value) {
    if (value == null || value.isBlank()) {
      return PAYMENT;
    }
    if ("checkin".equalsIgnoreCase(value)) {
      return CHECKIN;
    }
    if ("autopay".equalsIgnoreCase(value)) {
      return AUTOPAY;
    }
    return PAYMENT;
  }
}
