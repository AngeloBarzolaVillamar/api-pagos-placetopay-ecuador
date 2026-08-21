package com.placetopay.payments.domain.model;

import java.util.Objects;

/**
 * Dispersion entry for a checkout session.
 *
 * <p>Represents a split-payment agreement where part of the total amount
 * is dispersed to a specific merchant or agreement.
 *
 * @param agreement     agreement identifier (e.g. "1299")
 * @param agreementType type of agreement (e.g. "MERCHANT")
 * @param amount        monetary amount to disperse (currency + total)
 *
 * @see <a href="https://docs.placetopay.dev/en/checkout/api/reference/session#create-a-session">PlacetoPay Create Session</a>
 */
public record Dispersion(
    String agreement,
    String agreementType,
    Money amount) {

  /**
   * Compact constructor with validation.
   *
   * @throws NullPointerException if agreement, agreementType, or amount is null
   * @throws IllegalArgumentException if agreement or agreementType is blank
   */
  public Dispersion {
    Objects.requireNonNull(agreement, "agreement must not be null");
    if (agreement.isBlank()) {
      throw new IllegalArgumentException("agreement must not be blank");
    }
    Objects.requireNonNull(agreementType, "agreementType must not be null");
    if (agreementType.isBlank()) {
      throw new IllegalArgumentException("agreementType must not be blank");
    }
    Objects.requireNonNull(amount, "amount must not be null");
  }
}
