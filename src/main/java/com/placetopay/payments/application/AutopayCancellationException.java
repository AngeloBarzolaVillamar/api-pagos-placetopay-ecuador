package com.placetopay.payments.application;

/**
 * Thrown when the PlacetoPay AutoPay gateway rejects an autopay cancellation request.
 *
 * <p>Maps to HTTP 502 Bad Gateway — the upstream service returned an error status.
 */
public class AutopayCancellationException extends RuntimeException {

  private final String reason;

  /**
   * @param reason  the gateway reason code
   * @param message the gateway status message
   */
  public AutopayCancellationException(String reason, String message) {
    super(message != null ? message : "Autopay cancellation failed");
    this.reason = reason;
  }

  /**
   * @return the gateway reason code
   */
  public String getReason() {
    return reason;
  }
}
