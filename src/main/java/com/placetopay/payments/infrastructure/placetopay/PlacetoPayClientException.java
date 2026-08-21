package com.placetopay.payments.infrastructure.placetopay;

/**
 * Exception thrown when the PlacetoPay API returns a non-2xx HTTP status.
 *
 * <p>Contains the HTTP status code and the raw response body (if readable)
 * for diagnostic purposes. Sensitive data (secretKey, tranKey) is never
 * included in the message.
 */
public class PlacetoPayClientException extends RuntimeException {

  private final int statusCode;

  public PlacetoPayClientException(int statusCode, String message) {
    super("PlacetoPay API returned " + statusCode + ": " + message);
    this.statusCode = statusCode;
  }

  public int getStatusCode() {
    return statusCode;
  }
}
