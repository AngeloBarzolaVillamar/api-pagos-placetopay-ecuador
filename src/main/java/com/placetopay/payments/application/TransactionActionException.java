package com.placetopay.payments.application;

/**
 * Thrown when the checkout gateway rejects a transaction action request.
 *
 * <p>Maps to HTTP 502 Bad Gateway — the upstream service returned an error status.
 */
public class TransactionActionException extends RuntimeException {

  private final String action;
  private final String reason;

  /**
   * @param action the transaction action that failed (reverse, checkout, reauthorization, confirm,
   *     cancel)
   * @param reason the gateway reason code
   * @param message the gateway status message
   */
  public TransactionActionException(String action, String reason, String message) {
    super(message != null ? message : "Transaction action '" + action + "' failed");
    this.action = action;
    this.reason = reason;
  }

  /**
   * @return the action that failed
   */
  public String getAction() {
    return action;
  }

  /**
   * @return the gateway reason code
   */
  public String getReason() {
    return reason;
  }
}
