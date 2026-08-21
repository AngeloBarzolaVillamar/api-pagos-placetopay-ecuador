package com.placetopay.payments.application;

/**
 * Thrown when a subscription (token) is not found by its token string.
 *
 * <p>Maps to HTTP 404 Not Found.
 */
public class SubscriptionNotFoundException extends RuntimeException {

  private final String token;

  /**
   * @param token the subscription token that was not found
   */
  public SubscriptionNotFoundException(String token) {
    super("Subscription not found for token: " + token);
    this.token = token;
  }

  /**
   * @return the token that was not found
   */
  public String getToken() {
    return token;
  }
}
