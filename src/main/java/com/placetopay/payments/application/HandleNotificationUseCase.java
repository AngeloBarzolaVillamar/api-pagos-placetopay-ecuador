package com.placetopay.payments.application;

import com.placetopay.payments.application.dto.HandleNotificationResult;
import com.placetopay.payments.domain.gateway.EventPublisherPort;
import com.placetopay.payments.domain.gateway.SignatureValidatorPort;
import com.placetopay.payments.domain.model.DomainEvent;
import com.placetopay.payments.domain.model.PaymentSession;
import com.placetopay.payments.domain.model.PaymentStatus;
import com.placetopay.payments.domain.repository.PaymentSessionPort;
import com.placetopay.payments.domain.repository.WebhookLogPort;
import com.placetopay.payments.infrastructure.config.PaymentMetrics;
import com.placetopay.payments.infrastructure.placetopay.dto.NotificationRequest;
import com.placetopay.payments.infrastructure.placetopay.dto.PlacetoPayStatus;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * Use case for handling PlacetoPay webhook notifications.
 *
 * <p>Flow: validate signature → log webhook → find session by requestId → update status → persist.
 *
 * <p>The webhook log is always saved, whether the signature is valid or not, to maintain
 * a complete audit trail. Invalid signatures result in {@link InvalidSignatureException}
 * being thrown after the log is persisted.
 */
@Service
public class HandleNotificationUseCase {

  private static final Logger log = LoggerFactory.getLogger(HandleNotificationUseCase.class);
  private static final String SHA_256_PREFIX = "sha256:";

  private final PaymentSessionPort sessionPort;
  private final WebhookLogPort webhookLogPort;
  private final SignatureValidatorPort signatureValidator;
  private final EventPublisherPort eventPublisher;
  private final PaymentMetrics paymentMetrics;

  public HandleNotificationUseCase(
      PaymentSessionPort sessionPort,
      WebhookLogPort webhookLogPort,
      SignatureValidatorPort signatureValidator,
      EventPublisherPort eventPublisher,
      PaymentMetrics paymentMetrics) {
    this.sessionPort = sessionPort;
    this.webhookLogPort = webhookLogPort;
    this.signatureValidator = signatureValidator;
    this.eventPublisher = eventPublisher;
    this.paymentMetrics = paymentMetrics;
  }

  /**
   * Processes a PlacetoPay webhook notification.
   *
   * @param notification the notification payload from PlacetoPay
   * @param rawPayload the raw JSON string of the notification (for audit logging)
   * @return the result of processing the notification
   * @throws InvalidSignatureException if the signature validation fails
   */
  public HandleNotificationResult execute(NotificationRequest notification, String rawPayload) {
    long requestId = notification.requestId() != null ? notification.requestId() : 0L;
    PlacetoPayStatus status = notification.status();
    String statusStr = status != null ? status.status() : null;
    String statusReason = status != null ? status.reason() : null;
    String statusMessage = status != null ? status.message() : null;
    String statusDateStr = status != null ? status.date() : null;

    boolean valid =
        signatureValidator.validate(requestId, statusStr, statusDateStr, notification.signature());

    OffsetDateTime parsedStatusDate = parseStatusDate(statusDateStr);

    if (!valid) {
      log.warn(
          "Invalid webhook signature: requestId={}, reference={}",
          requestId,
          notification.reference());
      paymentMetrics.recordWebhookNotification("invalid");
      saveWebhookLog(
          notification,
          rawPayload,
          false,
          false,
          statusStr,
          statusReason,
          statusMessage,
          parsedStatusDate);
      throw new InvalidSignatureException(requestId);
    }

    var found = sessionPort.findByRequestId(requestId);
    boolean processed = false;
    String sessionStatus = null;

    if (found.isPresent()) {
      PaymentSession session = found.get();
      PaymentStatus newStatus = PaymentStatus.fromApiValue(statusStr);

      if (newStatus != null && newStatus != session.status()) {
        session =
            session.withStatus(newStatus, statusReason, statusMessage, parsedStatusDate, null);
        session = sessionPort.save(session);
        log.info(
            "Session status updated via webhook: reference={}, newStatus={}",
            session.merchantReference(),
            newStatus);
        publishStatusEvent(session, newStatus, statusReason, statusMessage);
        paymentMetrics.recordWebhookNotification(newStatus.name().toLowerCase());
      } else {
        log.debug(
            "Webhook received but status unchanged: reference={}, status={}",
            session.merchantReference(),
            session.status());
      }
      processed = true;
      sessionStatus = session.status().name();
    } else {
      log.warn("Webhook received for unknown requestId: {}", requestId);
      paymentMetrics.recordWebhookNotification("unknown");
    }

    saveWebhookLog(
        notification,
        rawPayload,
        true,
        processed,
        statusStr,
        statusReason,
        statusMessage,
        parsedStatusDate);

    return new HandleNotificationResult(
        requestId, notification.reference(), statusStr, processed, sessionStatus);
  }

  /**
   * Saves the webhook log entry.
   *
   * @param notification the original notification
   * @param rawPayload raw JSON payload
   * @param signatureValid whether the signature was valid
   * @param processed whether the session was found and updated
   * @param statusStr status code from notification
   * @param statusReason reason code from notification
   * @param statusMessage message from notification
   * @param parsedStatusDate parsed date-time from the notification, or null
   */
  private void saveWebhookLog(
      NotificationRequest notification,
      String rawPayload,
      boolean signatureValid,
      boolean processed,
      String statusStr,
      String statusReason,
      String statusMessage,
      OffsetDateTime parsedStatusDate) {

    WebhookLogPort.WebhookLogEntry entry =
        new WebhookLogPort.WebhookLogEntry(
            UUID.randomUUID(),
            notification.requestId(),
            notification.reference(),
            statusStr,
            statusReason,
            statusMessage,
            parsedStatusDate,
            notification.signature(),
            signatureValid,
            extractAlgorithm(notification.signature()),
            processed,
            processed ? OffsetDateTime.now() : null,
            rawPayload,
            OffsetDateTime.now());
    webhookLogPort.save(entry);
  }

  /**
   * Extracts the algorithm name from the signature prefix.
   *
   * @param signature the signature field
   * @return "SHA-256" or "SHA-1"
   */
  private String extractAlgorithm(String signature) {
    if (signature != null && signature.startsWith(SHA_256_PREFIX)) {
      return "SHA-256";
    }
    return "SHA-1";
  }

  /**
   * Parses an ISO 8601 date-time string from the notification.
   *
   * @param dateStr the date string, or null
   * @return parsed OffsetDateTime, or null if input is null/blank/unparseable
   */
  private OffsetDateTime parseStatusDate(String dateStr) {
    if (dateStr == null || dateStr.isBlank()) {
      return null;
    }
    try {
      return OffsetDateTime.parse(dateStr, DateTimeFormatter.ISO_OFFSET_DATE_TIME);
    } catch (DateTimeParseException e) {
      log.warn("Could not parse status date from notification: {}", dateStr);
      return null;
    }
  }

  /**
   * Publishes a domain event when the session status changes via webhook.
   *
   * <p>Only APPROVED and REJECTED transitions produce events. Other status changes
   * (FAILED, REFUNDED) are logged but not published as domain events in this iteration.
   *
   * @param session the updated session
   * @param newStatus the new status that was applied
   * @param reason the status reason from PlacetoPay
   * @param message the status message from PlacetoPay
   */
  private void publishStatusEvent(
      PaymentSession session, PaymentStatus newStatus, String reason, String message) {
    String eventType = null;
    if (newStatus == PaymentStatus.APPROVED) {
      eventType = "PaymentApproved";
    } else if (newStatus == PaymentStatus.REJECTED) {
      eventType = "PaymentRejected";
    }

    if (eventType != null) {
      String payload =
          EventPayload.of(
              "reference", session.merchantReference(),
              "requestId", session.requestId() != null ? session.requestId() : 0,
              "status", newStatus.name(),
              "reason", reason != null ? reason : "",
              "message", message != null ? message : "");
      try {
        eventPublisher.publish(
            DomainEvent.create(eventType, session.id(), "PaymentSession", payload));
      } catch (RuntimeException e) {
        log.warn(
            "Failed to publish {} event for session {}: {}",
            eventType,
            session.id(),
            e.getMessage());
      }
    }
  }
}
