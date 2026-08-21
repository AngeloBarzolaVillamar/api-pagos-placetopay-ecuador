package com.placetopay.payments.infrastructure.placetopay;

/**
 * Exception thrown when the PlacetoPay API returns a 5xx server error.
 *
 * <p>Extends {@link PlacetoPayClientException} to allow Resilience4j retry
 * to distinguish between retryable server errors (5xx) and non-retryable
 * client errors (4xx). Only 5xx errors are retried because they may be
 * transient (server overload, gateway timeout, etc.).
 */
public class PlacetoPayServerException extends PlacetoPayClientException {

  public PlacetoPayServerException(int statusCode, String message) {
    super(statusCode, message);
  }
}
