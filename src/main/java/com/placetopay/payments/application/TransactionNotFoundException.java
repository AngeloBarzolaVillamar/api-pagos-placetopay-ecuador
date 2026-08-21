package com.placetopay.payments.application;

/**
 * Thrown when a payment transaction is not found by its internal reference.
 *
 * <p>Maps to HTTP 404 Not Found.
 */
public class TransactionNotFoundException extends RuntimeException {

  private final Long internalReference;

  /**
   * @param internalReference the PlacetoPay internal reference that was not found
   */
  public TransactionNotFoundException(Long internalReference) {
    super("Payment transaction not found: internalReference=" + internalReference);
    this.internalReference = internalReference;
  }

  /**
   * @return the internal reference that was not found
   */
  public Long getInternalReference() {
    return internalReference;
  }
}
