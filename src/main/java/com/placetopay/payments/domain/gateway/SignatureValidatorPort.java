package com.placetopay.payments.domain.gateway;

/**
 * Domain port for validating PlacetoPay webhook notification signatures.
 *
 * <p>Defined in the domain layer so use cases depend on this abstraction,
 * not on the concrete infrastructure implementation.
 */
public interface SignatureValidatorPort {

  /**
   * Validates a webhook notification signature.
   *
   * @param requestId the session identifier assigned by PlacetoPay
   * @param status the status.status field from the notification
   * @param date the status.date field from the notification (ISO 8601)
   * @param signature the signature field from the notification (may include "sha256:" prefix)
   * @return {@code true} if the signature is valid, {@code false} otherwise
   */
  boolean validate(long requestId, String status, String date, String signature);
}
