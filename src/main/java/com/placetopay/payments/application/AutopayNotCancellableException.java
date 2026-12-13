package com.placetopay.payments.application;

/**
 * Thrown when an autopay cannot be cancelled because it is not in a cancellable status.
 *
 * <p>Maps to HTTP 409 Conflict — the autopay is already in a terminal status
 * (e.g. CANCELLED, FAILED, REJECTED) and cannot be cancelled again.
 */
public class AutopayNotCancellableException extends RuntimeException {

  private final String reference;
  private final String currentStatus;

  /**
   * @param reference    the merchant reference of the autopay
   * @param currentStatus the current status of the autopay
   */
  public AutopayNotCancellableException(String reference, String currentStatus) {
    super(
        "Autopay with reference '"
            + reference
            + "' cannot be cancelled — current status: "
            + currentStatus);
    this.reference = reference;
    this.currentStatus = currentStatus;
  }

  /**
   * Constructor for when the autopay cannot be cancelled for a reason other than its status,
   * such as missing PlacetoPay autopayId (authorization not completed yet).
   *
   * @param reference     the merchant reference of the autopay
   * @param currentStatus the current status of the autopay
   * @param customMessage a descriptive message explaining why cancellation is not possible
   */
  public AutopayNotCancellableException(
      String reference, String currentStatus, String customMessage) {
    super(customMessage);
    this.reference = reference;
    this.currentStatus = currentStatus;
  }

  public String getReference() {
    return reference;
  }

  public String getCurrentStatus() {
    return currentStatus;
  }
}
