package com.placetopay.payments.domain.model;

import java.util.Objects;

/**
 * Domain model representing subscription details for a checkout session.
 *
 * <p>When present in a {@link PaymentSession}, the PlacetoPay API creates a
 * subscription session that tokenizes the payer's payment method. The resulting
 * token and subtoken can be used for future charges without user interaction.
 *
 * @param reference unique business reference for the subscription
 * @param description subscription description shown to the payer
 * @see <a href="https://docs.placetopay.dev/en/checkout/create-session#subscription">PlacetoPay Subscription</a>
 */
public record SubscriptionDetails(String reference, String description) {

  /**
   * Compact constructor with validation.
   *
   * @throws NullPointerException if reference is null
   * @throws IllegalArgumentException if reference is blank
   */
  public SubscriptionDetails {
    Objects.requireNonNull(reference, "reference must not be null");
    if (reference.isBlank()) {
      throw new IllegalArgumentException("reference must not be blank");
    }
  }
}
