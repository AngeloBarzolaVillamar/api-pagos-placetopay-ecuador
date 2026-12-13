package com.placetopay.payments.application;

import com.placetopay.payments.application.command.CreatePaymentSessionCommand;
import com.placetopay.payments.application.dto.CreatePaymentSessionResult;
import com.placetopay.payments.domain.gateway.CheckoutGateway;
import com.placetopay.payments.domain.gateway.EventPublisherPort;
import com.placetopay.payments.domain.gateway.IdempotencyPort;
import com.placetopay.payments.domain.model.DomainEvent;
import com.placetopay.payments.domain.model.Money;
import com.placetopay.payments.domain.model.PaymentSession;
import com.placetopay.payments.domain.repository.PaymentSessionPort;
import com.placetopay.payments.infrastructure.config.PaymentMetrics;
import java.time.Duration;
import java.time.OffsetDateTime;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * Use case for creating a new payment session.
 *
 * <p>Orchestrates the flow: create domain session → call PlacetoPay gateway →
 * update with response → persist.
 *
 * <p>If the gateway returns a non-OK status, a {@link SessionCreationException} is
 * thrown and no session is persisted.
 */
@Service
public class CreatePaymentSessionUseCase {

  private static final Logger log = LoggerFactory.getLogger(CreatePaymentSessionUseCase.class);

  private final PaymentSessionPort sessionPort;
  private final CheckoutGateway checkoutGateway;
  private final IdempotencyPort idempotencyPort;
  private final EventPublisherPort eventPublisher;
  private final PaymentMetrics paymentMetrics;
  private final int expirationMinutes;

  /**
   * @param sessionPort persistence port
   * @param checkoutGateway PlacetoPay gateway port
   * @param idempotencyPort idempotency control port
   * @param eventPublisher domain event publisher port
   * @param paymentMetrics custom metrics recorder
   * @param expirationMinutes session expiration time in minutes (from placetopay.time-expiration)
   */
  public CreatePaymentSessionUseCase(
      PaymentSessionPort sessionPort,
      CheckoutGateway checkoutGateway,
      IdempotencyPort idempotencyPort,
      EventPublisherPort eventPublisher,
      PaymentMetrics paymentMetrics,
      @Value("${placetopay.time-expiration:15}") int expirationMinutes) {
    this.sessionPort = sessionPort;
    this.checkoutGateway = checkoutGateway;
    this.idempotencyPort = idempotencyPort;
    this.eventPublisher = eventPublisher;
    this.paymentMetrics = paymentMetrics;
    this.expirationMinutes = expirationMinutes;
  }

  /**
   * Executes the create payment session flow.
   *
   * <p>Acquires an idempotency lock on the merchant reference before proceeding.
   * If the lock cannot be acquired (duplicate request), a {@link
   * DuplicateSessionException} is thrown. On gateway failure, the lock is released
   * so the client can retry.
   *
   * @param command input data from the API layer
   * @return the created session result with requestId and processUrl
   * @throws DuplicateSessionException if a session with the same reference is already being processed
   * @throws SessionCreationException if the gateway returns a non-OK status
   */
  public CreatePaymentSessionResult execute(CreatePaymentSessionCommand command) {
    String reference = command.merchantReference();
    Duration lockTtl = Duration.ofMinutes(expirationMinutes + 5);
    long startNanos = System.nanoTime();

    if (!idempotencyPort.tryAcquire(reference, lockTtl)) {
      log.warn("Duplicate session creation attempt for reference={}", reference);
      throw new DuplicateSessionException(reference);
    }

    boolean gatewaySucceeded = false;
    try {
      PaymentSession session =
          PaymentSession.create(
              reference,
              new Money(command.currency(), command.amount()),
              command.description(),
              command.allowPartial(),
              command.subscribe(),
              command.subscription(),
              command.recurring(),
              command.dispersion(),
              command.returnUrl(),
              command.cancelUrl(),
              command.ipAddress(),
              command.userAgent(),
              command.locale(),
              OffsetDateTime.now().plusMinutes(expirationMinutes),
              command.sessionType());

      CheckoutGateway.CreateSessionResult gatewayResult = checkoutGateway.createSession(session);

      if (!"OK".equals(gatewayResult.status())) {
        log.warn(
            "PlacetoPay rejected session creation: status={}, reason={}, message={}",
            gatewayResult.status(),
            gatewayResult.reason(),
            gatewayResult.message());
        throw new SessionCreationException(gatewayResult.reason(), gatewayResult.message());
      }

      gatewaySucceeded = true;

      session =
          session.withPlacetoPayResponse(gatewayResult.requestId(), gatewayResult.processUrl());
      session = sessionPort.save(session);
      sessionPort.updateRawData(
          session.id(), gatewayResult.rawRequest(), gatewayResult.rawResponse());

      log.info(
          "Payment session created: id={}, reference={}, requestId={}",
          session.id(),
          session.merchantReference(),
          session.requestId());

      if (command.subscribe()) {
        publishSubscriptionCreatedEvent(session);
      }

      paymentMetrics.recordSessionCreated(session.sessionType().name());
      paymentMetrics.recordSessionCreationDuration(
          session.sessionType().name(), Duration.ofNanos(System.nanoTime() - startNanos));

      return new CreatePaymentSessionResult(
          session.id(),
          session.requestId(),
          session.merchantReference(),
          session.status().name(),
          session.processUrl(),
          session.statusMessage());
    } catch (RuntimeException e) {
      // Release lock only if gateway hadn't succeeded — allows retry without
      // creating duplicate PlacetoPay sessions. If gateway succeeded but DB
      // save failed, keep the lock to prevent duplicates (TTL will expire it).
      if (!gatewaySucceeded) {
        idempotencyPort.release(reference);
      }
      throw e;
    }
  }

  private void publishSubscriptionCreatedEvent(PaymentSession session) {
    String payload =
        EventPayload.of(
            "reference",
            session.merchantReference(),
            "requestId",
            session.requestId() != null ? session.requestId() : 0,
            "subscribe",
            true);
    try {
      eventPublisher.publish(
          DomainEvent.create("SubscriptionCreated", session.id(), "PaymentSession", payload));
    } catch (RuntimeException e) {
      log.warn(
          "Failed to publish SubscriptionCreated event for session {}: {}",
          session.id(),
          e.getMessage());
    }
  }
}
