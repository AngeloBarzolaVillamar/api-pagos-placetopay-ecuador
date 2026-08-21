package com.placetopay.payments.application;

import com.placetopay.payments.application.command.CreateAutopaySessionCommand;
import com.placetopay.payments.application.dto.CreateAutopaySessionResult;
import com.placetopay.payments.domain.gateway.AutopayGateway;
import com.placetopay.payments.domain.gateway.AutopayGateway.CreateAutopaySessionRequest;
import com.placetopay.payments.domain.gateway.EventPublisherPort;
import com.placetopay.payments.domain.gateway.IdempotencyPort;
import com.placetopay.payments.domain.model.Autopay;
import com.placetopay.payments.domain.model.AutopayRecurringConfig;
import com.placetopay.payments.domain.model.DomainEvent;
import com.placetopay.payments.domain.model.Money;
import com.placetopay.payments.domain.model.PaymentSession;
import com.placetopay.payments.domain.model.SessionType;
import com.placetopay.payments.domain.repository.AutopayPort;
import com.placetopay.payments.domain.repository.PaymentSessionPort;
import com.placetopay.payments.infrastructure.config.PaymentMetrics;
import java.time.Duration;
import java.time.OffsetDateTime;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * Use case for creating an autopay session via the PlacetoPay AutoPay API.
 *
 * <p>Orchestrates the creation of a {@link PaymentSession} with type {@code AUTOPAY},
 * calls the {@link AutopayGateway} to create the session in PlacetoPay, persists both
 * the session and a preliminary {@link Autopay} record with the configuration, and
 * returns the process URL for payer redirection.
 *
 * <p>Idempotency is enforced via {@link IdempotencyPort} using the merchant reference
 * as the lock key. On gateway failure, the lock is released to allow retry.
 */
@Service
public class CreateAutopaySessionUseCase {

  private static final Logger log = LoggerFactory.getLogger(CreateAutopaySessionUseCase.class);

  private final PaymentSessionPort sessionPort;
  private final AutopayPort autopayPort;
  private final AutopayGateway autopayGateway;
  private final IdempotencyPort idempotencyPort;
  private final EventPublisherPort eventPublisher;
  private final PaymentMetrics paymentMetrics;
  private final int expirationMinutes;

  public CreateAutopaySessionUseCase(
      PaymentSessionPort sessionPort,
      AutopayPort autopayPort,
      AutopayGateway autopayGateway,
      IdempotencyPort idempotencyPort,
      EventPublisherPort eventPublisher,
      PaymentMetrics paymentMetrics,
      @Value("${placetopay.time-expiration:15}") int expirationMinutes) {
    this.sessionPort = sessionPort;
    this.autopayPort = autopayPort;
    this.autopayGateway = autopayGateway;
    this.idempotencyPort = idempotencyPort;
    this.eventPublisher = eventPublisher;
    this.paymentMetrics = paymentMetrics;
    this.expirationMinutes = expirationMinutes;
  }

  /**
   * Creates an autopay session in PlacetoPay and persists it locally.
   *
   * @param command the autopay session creation command
   * @return the result with session id, requestId, and processUrl
   * @throws DuplicateSessionException if a session with the same reference already exists
   * @throws AutopaySessionException if PlacetoPay rejects the request
   */
  public CreateAutopaySessionResult execute(CreateAutopaySessionCommand command) {
    String reference = command.reference();
    Duration lockTtl = Duration.ofMinutes(expirationMinutes + 5);
    long startNanos = System.nanoTime();

    if (!idempotencyPort.tryAcquire(reference, lockTtl)) {
      log.warn("Duplicate autopay session creation attempt for reference={}", reference);
      throw new DuplicateSessionException(reference);
    }

    boolean gatewaySucceeded = false;
    try {
      PaymentSession session =
          PaymentSession.create(
              reference,
              command.amount(),
              command.description(),
              false,
              false,
              null,
              null,
              null,
              command.returnUrl(),
              command.cancelUrl(),
              command.ipAddress(),
              command.userAgent(),
              command.locale(),
              OffsetDateTime.now().plusMinutes(expirationMinutes),
              SessionType.AUTOPAY);

      CreateAutopaySessionRequest gatewayRequest =
          new CreateAutopaySessionRequest(
              reference,
              command.description(),
              command.action(),
              command.dueDay(),
              command.recurringConfig(),
              command.amount(),
              command.returnUrl(),
              command.cancelUrl(),
              command.ipAddress(),
              command.userAgent(),
              command.locale());

      AutopayGateway.CreateAutopaySessionResult gatewayResult =
          autopayGateway.createAutopaySession(gatewayRequest);

      if (!"OK".equals(gatewayResult.status())) {
        log.warn(
            "PlacetoPay rejected autopay session creation: status={}, reason={}, message={}",
            gatewayResult.status(),
            gatewayResult.reason(),
            gatewayResult.message());
        throw new AutopaySessionException(gatewayResult.reason(), gatewayResult.message());
      }

      gatewaySucceeded = true;

      session = session.withPlacetoPayResponse(gatewayResult.requestId(), gatewayResult.processUrl());
      session = sessionPort.save(session);

      AutopayRecurringConfig rc = command.recurringConfig();
      Autopay autopay =
          Autopay.create(
              session.id(),
              null,
              null,
              "PENDING",
              null,
              null,
              null,
              reference,
              command.description(),
              command.action(),
              command.dueDay(),
              rc.recurringType(),
              rc.periodicity(),
              rc.interval(),
              rc.maxPeriods(),
              rc.startDate(),
              rc.nextPayment(),
              rc.dueDate(),
              rc.notificationUrl(),
              command.amount().currency(),
              command.amount().total(),
              null,
              null,
              null,
              null,
              null);
      autopayPort.save(autopay);

      log.info(
          "Autopay session created: id={}, reference={}, requestId={}",
          session.id(),
          session.merchantReference(),
          session.requestId());

      publishAutopayRegisteredEvent(session, autopay);

      paymentMetrics.recordAutopaySessionCreated();
      paymentMetrics.recordSessionCreationDuration(
          SessionType.AUTOPAY.name(), Duration.ofNanos(System.nanoTime() - startNanos));

      return new CreateAutopaySessionResult(
          session.id(),
          session.requestId(),
          session.merchantReference(),
          session.status().name(),
          session.processUrl(),
          session.statusMessage());
    } catch (RuntimeException e) {
      if (!gatewaySucceeded) {
        idempotencyPort.release(reference);
      }
      throw e;
    }
  }

  private void publishAutopayRegisteredEvent(PaymentSession session, Autopay autopay) {
    String payload =
        EventPayload.of(
            "reference", session.merchantReference(),
            "sessionId", session.id(),
            "autopayId", autopay.id(),
            "action", autopay.action() != null ? autopay.action() : "");
    try {
      eventPublisher.publish(
          DomainEvent.create("AutopayRegistered", autopay.id(), "Autopay", payload));
    } catch (RuntimeException e) {
      log.warn(
          "Failed to publish AutopayRegistered event for autopay {}: {}",
          autopay.id(),
          e.getMessage());
    }
  }
}
