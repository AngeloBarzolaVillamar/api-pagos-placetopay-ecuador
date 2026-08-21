package com.placetopay.payments.application;

/**
 * Thrown when a duplicate payment session creation is detected via idempotency
 * control.
 *
 * <p>Maps to HTTP 409 Conflict — a session with the same merchant reference
 * is already being processed or exists.
 */
public class DuplicateSessionException extends RuntimeException {

  private final String merchantReference;

  /**
   * @param merchantReference the duplicate business reference
   */
  public DuplicateSessionException(String merchantReference) {
    super("A session with reference '" + merchantReference + "' is already being processed");
    this.merchantReference = merchantReference;
  }

  /**
   * @return the duplicate merchant reference
   */
  public String getMerchantReference() {
    return merchantReference;
  }
}
