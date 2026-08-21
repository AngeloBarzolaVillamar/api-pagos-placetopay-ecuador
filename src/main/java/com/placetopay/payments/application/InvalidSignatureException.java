package com.placetopay.payments.application;

/**
 * Thrown when a PlacetoPay webhook notification signature fails validation.
 *
 * <p>Maps to HTTP 401 Unauthorized — the notification cannot be trusted.
 */
public class InvalidSignatureException extends RuntimeException {

  private final long requestId;

  /**
   * @param requestId the PlacetoPay session identifier from the notification
   */
  public InvalidSignatureException(long requestId) {
    super("Invalid webhook signature for requestId: " + requestId);
    this.requestId = requestId;
  }

  /**
   * @return the PlacetoPay session identifier from the notification
   */
  public long getRequestId() {
    return requestId;
  }
}
