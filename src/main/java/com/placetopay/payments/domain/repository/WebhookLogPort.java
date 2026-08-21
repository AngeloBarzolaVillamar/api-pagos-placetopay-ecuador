package com.placetopay.payments.domain.repository;

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * Domain port for webhook notification log persistence.
 *
 * <p>Provides an audit trail for all incoming PlacetoPay webhook notifications,
 * whether the signature was valid or not, and whether the session was found and updated.
 */
public interface WebhookLogPort {

  /**
   * Log entry record capturing all relevant data from a webhook notification.
   *
   * @param id unique identifier for the log entry
   * @param requestId PlacetoPay session identifier from the notification
   * @param reference merchant business reference from the notification
   * @param status status code from the notification (e.g. APPROVED, REJECTED)
   * @param statusReason reason code from the notification
   * @param statusMessage human-readable status message
   * @param statusDate date-time of the status update from PlacetoPay
   * @param signature the signature field from the notification
   * @param signatureValid whether the signature was validated successfully
   * @param signatureAlgorithm algorithm used (SHA-256 or SHA-1)
   * @param processed whether the notification was processed (session found and updated)
   * @param processedAt date-time when the notification was processed
   * @param payload raw JSON payload of the notification
   * @param receivedAt date-time when the notification was received
   */
  record WebhookLogEntry(
      UUID id,
      Long requestId,
      String reference,
      String status,
      String statusReason,
      String statusMessage,
      OffsetDateTime statusDate,
      String signature,
      boolean signatureValid,
      String signatureAlgorithm,
      boolean processed,
      OffsetDateTime processedAt,
      String payload,
      OffsetDateTime receivedAt) {}

  /**
   * Persists a webhook log entry.
   *
   * @param entry the log entry to persist
   */
  void save(WebhookLogEntry entry);
}
