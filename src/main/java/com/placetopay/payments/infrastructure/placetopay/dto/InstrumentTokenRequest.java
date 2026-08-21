package com.placetopay.payments.infrastructure.placetopay.dto;

/**
 * Instrument containing the token for a collect request.
 *
 * <p>Wraps the token object that holds the subscription token string
 * obtained from a prior tokenization (subscription) process.
 *
 * @param token the token holder with the subscription token string
 *
 * @see <a href="https://docs.placetopay.dev/en/checkout/api/reference/token#charge-using-token">PlacetoPay Collect</a>
 */
public record InstrumentTokenRequest(TokenHolder token) {

  /**
   * Holder for the subscription token string.
   *
   * @param token the full token string from a prior subscription
   */
  public record TokenHolder(String token) {}
}
