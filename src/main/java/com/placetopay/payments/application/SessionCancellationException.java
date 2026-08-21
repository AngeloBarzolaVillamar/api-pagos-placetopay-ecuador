package com.placetopay.payments.application;

/**
 * Thrown when the checkout gateway rejects a session cancellation request.
 *
 * <p>Maps to HTTP 502 Bad Gateway — the upstream service returned an error status.
 */
public class SessionCancellationException extends RuntimeException {

  private final String reason;

  /**
   * @param reason the gateway reason code
   * @param message the gateway status message
   */
  public SessionCancellationException(String reason, String message) {
    super(message != null ? message : "Session cancellation failed");
    this.reason = reason;
  }

  /**
   * @return the gateway reason code
   */
  public String getReason() {
    return reason;
  }
}
