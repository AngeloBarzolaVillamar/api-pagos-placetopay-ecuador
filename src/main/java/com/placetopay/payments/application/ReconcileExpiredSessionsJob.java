package com.placetopay.payments.application;

import com.placetopay.payments.domain.gateway.CheckoutGateway;
import com.placetopay.payments.domain.model.PaymentSession;
import com.placetopay.payments.domain.model.PaymentStatus;
import com.placetopay.payments.domain.repository.PaymentSessionPort;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

/**
 * Scheduled job that reconciles expired PENDING payment sessions against PlacetoPay.
 *
 * <p>Periodically queries the local database for sessions with PENDING status whose
 * {@code expirationAt} has passed. For each expired session:
 * <ul>
 *   <li>If the session has a {@code requestId}, queries PlacetoPay for the real status.
 *       If the gateway returns a terminal status (APPROVED, REJECTED, FAILED), the
 *       local session is updated to match.
 *   <li>If the gateway still reports PENDING (or the session has no requestId), the
 *       session is marked as REJECTED locally since it has expired without completion.
 * </ul>
 *
 * <p>This ensures the local state converges with PlacetoPay even if webhook
 * notifications were missed.
 */
@Service
public class ReconcileExpiredSessionsJob {

  private static final Logger log = LoggerFactory.getLogger(ReconcileExpiredSessionsJob.class);

  private final PaymentSessionPort sessionPort;
  private final CheckoutGateway checkoutGateway;

  public ReconcileExpiredSessionsJob(
      PaymentSessionPort sessionPort, CheckoutGateway checkoutGateway) {
    this.sessionPort = sessionPort;
    this.checkoutGateway = checkoutGateway;
  }

  /**
   * Executes the reconciliation cycle.
   *
   * <p>Triggered by Spring's {@code @Scheduled} using a cron expression configured via
   * {@code placetopay.reconcile.cron} (default: every 5 minutes).
   */
  @Scheduled(cron = "${placetopay.reconcile.cron:0 */5 * * * *}")
  public void reconcile() {
    OffsetDateTime now = OffsetDateTime.now();
    log.info("Starting reconciliation of expired PENDING sessions at {}", now);

    List<PaymentSession> expiredSessions = sessionPort.findExpiredPendingSessions(now);

    if (expiredSessions.isEmpty()) {
      log.debug("No expired PENDING sessions found");
      return;
    }

    log.info("Found {} expired PENDING sessions to reconcile", expiredSessions.size());

    int reconciled = 0;
    int errors = 0;

    for (PaymentSession session : expiredSessions) {
      try {
        reconcileSession(session);
        reconciled++;
      } catch (Exception e) {
        errors++;
        log.warn(
            "Failed to reconcile session: reference={}, error={}",
            session.merchantReference(),
            e.getMessage());
      }
    }

    log.info(
        "Reconciliation complete: {} sessions reconciled, {} errors out of {} total",
        reconciled,
        errors,
        expiredSessions.size());
  }

  /**
   * Reconciles a single expired PENDING session against PlacetoPay.
   *
   * <p>If the session has a requestId, queries the gateway for the current status:
   * <ul>
   *   <li>If the gateway returns a terminal status, updates the local session.
   *   <li>If the gateway still returns PENDING, marks the session as REJECTED
   *       since it has expired.
   * </ul>
   *
   * <p>If the session has no requestId (never created in PlacetoPay), marks it as
   * REJECTED directly.
   *
   * @param session the expired PENDING session to reconcile
   */
  private void reconcileSession(PaymentSession session) {
    if (session.requestId() == null) {
      markAsRejected(session, "EX", "Session expired without being created in PlacetoPay");
      return;
    }

    CheckoutGateway.QuerySessionResult gatewayResult =
        checkoutGateway.querySessionStatus(session.requestId());

    PaymentStatus gatewayStatus = PaymentStatus.fromApiValue(gatewayResult.status());

    if (gatewayStatus != null && gatewayStatus != PaymentStatus.PENDING) {
      OffsetDateTime statusDate = parseStatusDate(gatewayResult.statusDate());
      session =
          session.withStatus(
              gatewayStatus,
              gatewayResult.reason(),
              gatewayResult.message(),
              statusDate,
              gatewayResult.paymentMethod());
      sessionPort.save(session);
      log.info(
          "Session reconciled from gateway: reference={}, newStatus={}",
          session.merchantReference(),
          gatewayStatus);
    } else {
      markAsRejected(session, "EX", "Session expired while still PENDING in PlacetoPay");
    }
  }

  /**
   * Marks a session as REJECTED with an expiration reason.
   *
   * @param session the session to reject
   * @param reason the reason code (EX = expired)
   * @param message human-readable message
   */
  private void markAsRejected(PaymentSession session, String reason, String message) {
    session =
        session.withStatus(
            PaymentStatus.REJECTED, reason, message, OffsetDateTime.now(), null);
    sessionPort.save(session);
    log.info(
        "Session marked as REJECTED (expired): reference={}", session.merchantReference());
  }

  /**
   * Parses an ISO 8601 date-time string from the gateway response.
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
      log.warn("Could not parse status date from gateway: {}", dateStr);
      return null;
    }
  }
}
