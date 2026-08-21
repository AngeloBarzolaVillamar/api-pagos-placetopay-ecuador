package com.placetopay.payments.infrastructure.placetopay;

/**
 * Exception thrown when the Resilience4j circuit breaker is open and the
 * PlacetoPay API call is rejected without attempting a request.
 *
 * <p>This is a 503-equivalent — the service is temporarily unavailable because
 * the upstream API has been failing repeatedly. The circuit will transition
 * to half-open after the configured wait duration.
 */
public class PlacetoPayCircuitOpenException extends RuntimeException {

  private final String operation;

  public PlacetoPayCircuitOpenException(String operation, Throwable cause) {
    super("Circuit breaker open for PlacetoPay operation: " + operation, cause);
    this.operation = operation;
  }

  public String getOperation() {
    return operation;
  }
}
