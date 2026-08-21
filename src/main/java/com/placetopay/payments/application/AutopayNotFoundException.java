package com.placetopay.payments.application;

/**
 * Thrown when an autopay is not found by its merchant reference.
 *
 * <p>Mapped to HTTP 404 by {@link com.placetopay.payments.api.GlobalExceptionHandler}.
 */
public class AutopayNotFoundException extends RuntimeException {

  private final String reference;

  public AutopayNotFoundException(String reference) {
    super("Autopay not found for reference: " + reference);
    this.reference = reference;
  }

  public String getReference() {
    return reference;
  }
}
