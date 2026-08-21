package com.placetopay.payments.application;

/**
 * Thrown when attempting to cancel a session that is not in PENDING status.
 *
 * <p>Maps to HTTP 409 Conflict — the session is already in a terminal status
 * (APPROVED, REJECTED, FAILED, REFUNDED) and cannot be cancelled.
 */
public class SessionNotPendingException extends RuntimeException {

  private final String merchantReference;
  private final String currentStatus;

  /**
   * @param merchantReference the business reference of the session
   * @param currentStatus the current status of the session
   */
  public SessionNotPendingException(String merchantReference, String currentStatus) {
    super(
        "Session '"
            + merchantReference
            + "' cannot be cancelled — current status: "
            + currentStatus);
    this.merchantReference = merchantReference;
    this.currentStatus = currentStatus;
  }

  /**
   * @return the merchant reference of the session
   */
  public String getMerchantReference() {
    return merchantReference;
  }

  /**
   * @return the current status of the session
   */
  public String getCurrentStatus() {
    return currentStatus;
  }
}
