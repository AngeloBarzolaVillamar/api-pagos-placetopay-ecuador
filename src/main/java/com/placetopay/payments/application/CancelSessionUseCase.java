package com.placetopay.payments.application;

import com.placetopay.payments.application.dto.CancelPaymentSessionResult;
import com.placetopay.payments.domain.gateway.CheckoutGateway;
import com.placetopay.payments.domain.model.PaymentSession;
import com.placetopay.payments.domain.model.PaymentStatus;
import com.placetopay.payments.domain.repository.PaymentSessionPort;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * Use case for cancelling a pending payment session by merchant reference.
 *
 * <p>Flow: find session in local DB → verify PENDING → call PlacetoPay cancel →
 * update local DB with new status → return details.
 *
 * <p>Only PENDING sessions can be cancelled. Sessions in terminal statuses
 * (APPROVED, REJECTED, FAILED, REFUNDED) cannot be cancelled.
 */
@Service
public class CancelSessionUseCase {

  private static final Logger log = LoggerFactory.getLogger(CancelSessionUseCase.class);

  private final PaymentSessionPort sessionPort;
  private final CheckoutGateway checkoutGateway;

  public CancelSessionUseCase(PaymentSessionPort sessionPort, CheckoutGateway checkoutGateway) {
    this.sessionPort = sessionPort;
    this.checkoutGateway = checkoutGateway;
  }

  /**
   * Executes the cancel payment session flow.
   *
   * @param merchantReference the business reference of the session to cancel
   * @return the cancelled session details
   * @throws SessionNotFoundException if no session exists with the given reference
   * @throws SessionNotPendingException if the session is not in PENDING status
   * @throws SessionCancellationException if the gateway rejects the cancellation
   */
  public CancelPaymentSessionResult execute(String merchantReference) {
    PaymentSession session =
        sessionPort
            .findByMerchantReference(merchantReference)
            .orElseThrow(() -> new SessionNotFoundException(merchantReference));

    if (!session.isPending()) {
      throw new SessionNotPendingException(merchantReference, session.status().name());
    }

    if (session.requestId() == null) {
      throw new SessionCancellationException(
          "NO_REQUEST_ID", "Session has no PlacetoPay requestId — cannot cancel");
    }

    CheckoutGateway.CancelSessionResult gatewayResult =
        checkoutGateway.cancelSession(session.requestId());

    if (!"OK".equals(gatewayResult.status())) {
      log.warn(
          "PlacetoPay rejected session cancellation: status={}, reason={}, message={}",
          gatewayResult.status(),
          gatewayResult.reason(),
          gatewayResult.message());
      throw new SessionCancellationException(gatewayResult.reason(), gatewayResult.message());
    }

    PaymentStatus newStatus = PaymentStatus.fromApiValue(gatewayResult.sessionStatus());
    if (newStatus == null) {
      newStatus = PaymentStatus.REJECTED;
    }

    OffsetDateTime statusDate = parseStatusDate(gatewayResult.sessionStatusDate());

    session =
        session.withStatus(
            newStatus,
            gatewayResult.sessionReason() != null
                ? gatewayResult.sessionReason()
                : gatewayResult.reason(),
            gatewayResult.sessionMessage() != null
                ? gatewayResult.sessionMessage()
                : gatewayResult.message(),
            statusDate,
            session.paymentMethod());
    session = sessionPort.save(session);

    log.info(
        "Payment session cancelled: reference={}, requestId={}, newStatus={}",
        session.merchantReference(),
        session.requestId(),
        session.status());

    return new CancelPaymentSessionResult(
        session.id(),
        session.requestId(),
        session.merchantReference(),
        session.status().name(),
        session.statusReason(),
        session.statusMessage(),
        session.processUrl(),
        session.amount().currency(),
        session.amount().total(),
        session.createdAt(),
        session.updatedAt());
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
