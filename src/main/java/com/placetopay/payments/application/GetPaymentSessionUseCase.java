package com.placetopay.payments.application;

import com.placetopay.payments.application.dto.GetPaymentSessionResult;
import com.placetopay.payments.domain.gateway.CheckoutGateway;
import com.placetopay.payments.domain.model.PaymentSession;
import com.placetopay.payments.domain.model.PaymentStatus;
import com.placetopay.payments.domain.model.Subscription;
import com.placetopay.payments.domain.repository.PaymentSessionPort;
import com.placetopay.payments.domain.repository.SubscriptionPort;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * Use case for querying a payment session by merchant reference.
 *
 * <p>Flow: find session in local DB → if PENDING, refresh from PlacetoPay → return details.
 *
 * <p>Terminal sessions (APPROVED, REJECTED, FAILED, REFUNDED) are returned directly
 * from the local database without calling PlacetoPay, since their status is final.
 */
@Service
public class GetPaymentSessionUseCase {

  private static final Logger log = LoggerFactory.getLogger(GetPaymentSessionUseCase.class);

  private final PaymentSessionPort sessionPort;
  private final CheckoutGateway checkoutGateway;
  private final SubscriptionPort subscriptionPort;

  public GetPaymentSessionUseCase(
      PaymentSessionPort sessionPort,
      CheckoutGateway checkoutGateway,
      SubscriptionPort subscriptionPort) {
    this.sessionPort = sessionPort;
    this.checkoutGateway = checkoutGateway;
    this.subscriptionPort = subscriptionPort;
  }

  /**
   * Executes the query payment session flow.
   *
   * @param merchantReference the business reference to look up
   * @return the session details
   * @throws SessionNotFoundException if no session exists with the given reference
   */
  public GetPaymentSessionResult execute(String merchantReference) {
    PaymentSession session =
        sessionPort
            .findByMerchantReference(merchantReference)
            .orElseThrow(() -> new SessionNotFoundException(merchantReference));

    List<Subscription> subscriptions = List.of();
    if (session.isPending() && session.requestId() != null) {
      session = refreshFromGateway(session);
    }

    if (session.subscription() != null || session.subscribe()) {
      subscriptions = subscriptionPort.findByPaymentSessionId(session.id());
    }

    return new GetPaymentSessionResult(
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
        session.updatedAt(),
        subscriptions.stream().map(this::toSubscriptionSummary).toList());
  }

  /**
   * Queries PlacetoPay for the current session status and updates the local DB if changed.
   *
   * @param session the current local session (must be PENDING with a requestId)
   * @return the updated session, or the original if no change occurred
   */
  private PaymentSession refreshFromGateway(PaymentSession session) {
    CheckoutGateway.QuerySessionResult gatewayResult =
        checkoutGateway.querySessionStatus(session.requestId());

    PaymentStatus newStatus = PaymentStatus.fromApiValue(gatewayResult.status());
    if (newStatus == null || newStatus == session.status()) {
      log.debug(
          "Session status unchanged: reference={}, status={}",
          session.merchantReference(),
          session.status());
      return session;
    }

    OffsetDateTime statusDate = parseStatusDate(gatewayResult.statusDate());

    session =
        session.withStatus(
            newStatus,
            gatewayResult.reason(),
            gatewayResult.message(),
            statusDate,
            gatewayResult.paymentMethod());
    session = sessionPort.save(session);

    persistSubscriptionIfPresent(session, gatewayResult);

    log.info(
        "Session status refreshed: reference={}, oldStatus={}, newStatus={}",
        session.merchantReference(),
        session.status(),
        newStatus);

    return session;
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

  /**
   * Persists subscription data from the gateway query result if present.
   *
   * <p>When the gateway returns subscription information (token, subtoken, etc.),
   * a {@link Subscription} is created and saved via {@link SubscriptionPort}.
   * If a subscription with the same token already exists, it is updated.
   *
   * @param session the payment session that owns the subscription
   * @param gatewayResult the gateway query result containing subscription data
   */
  private void persistSubscriptionIfPresent(
      PaymentSession session, CheckoutGateway.QuerySessionResult gatewayResult) {
    CheckoutGateway.SubscriptionQueryResult subResult = gatewayResult.subscription();
    if (subResult == null || subResult.token() == null) {
      return;
    }

    Optional<Subscription> existing = subscriptionPort.findByToken(subResult.token());
    if (existing.isPresent()) {
      log.debug(
          "Subscription already persisted for token, skipping: sessionId={}",
          session.id());
      return;
    }

    OffsetDateTime statusDate = null; // subscription status date not available from query result

    LocalDate validUntil = null;
    if (subResult.validUntil() != null && !subResult.validUntil().isBlank()) {
      try {
        validUntil = LocalDate.parse(subResult.validUntil());
      } catch (DateTimeParseException e) {
        log.warn("Could not parse validUntil from subscription: {}", subResult.validUntil());
      }
    }

    Integer installments = null;
    if (subResult.installments() != null && !subResult.installments().isBlank()) {
      try {
        installments = Integer.parseInt(subResult.installments());
      } catch (NumberFormatException e) {
        log.warn("Could not parse installments from subscription: {}", subResult.installments());
      }
    }

    Subscription subscription =
        Subscription.create(
            session.id(),
            subResult.status(),
            null,
            null,
            statusDate,
            subResult.type(),
            subResult.token(),
            subResult.subtoken(),
            subResult.franchise(),
            subResult.franchiseName(),
            subResult.issuerName(),
            subResult.lastDigits(),
            validUntil,
            installments,
            subResult.instrumentData());

    subscriptionPort.save(subscription);

    log.info(
        "Subscription persisted: sessionId={}, subtoken={}, franchise={}",
        session.id(),
        subResult.subtoken(),
        subResult.franchise());
  }

  /**
   * Maps a domain Subscription to a summary DTO for the API response.
   *
   * @param subscription the subscription to map
   * @return a summary with token, subtoken, franchise, and status
   */
  private GetPaymentSessionResult.SubscriptionSummary toSubscriptionSummary(
      Subscription subscription) {
    return new GetPaymentSessionResult.SubscriptionSummary(
        subscription.id(),
        subscription.status(),
        subscription.type(),
        subscription.token(),
        subscription.subtoken(),
        subscription.franchise(),
        subscription.franchiseName(),
        subscription.lastDigits(),
        subscription.validUntil());
  }
}
