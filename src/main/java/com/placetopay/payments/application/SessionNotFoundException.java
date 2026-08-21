package com.placetopay.payments.application;

/**
 * Thrown when a payment session is not found by its merchant reference.
 *
 * <p>Maps to HTTP 404 Not Found.
 */
public class SessionNotFoundException extends RuntimeException {

  private final String merchantReference;

  /**
   * @param merchantReference the reference that was not found
   */
  public SessionNotFoundException(String merchantReference) {
    super("Payment session not found: " + merchantReference);
    this.merchantReference = merchantReference;
  }

  /**
   * @return the merchant reference that was not found
   */
  public String getMerchantReference() {
    return merchantReference;
  }
}
