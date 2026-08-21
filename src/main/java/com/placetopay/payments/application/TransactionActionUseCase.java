package com.placetopay.payments.application;

import com.placetopay.payments.application.dto.TransactionActionResult;
import com.placetopay.payments.domain.gateway.CheckoutGateway;
import com.placetopay.payments.domain.gateway.CheckoutGateway.TransactionActionRequest;
import com.placetopay.payments.domain.gateway.EventPublisherPort;
import com.placetopay.payments.domain.model.DomainEvent;
import com.placetopay.payments.domain.model.Transaction;
import com.placetopay.payments.domain.model.TransactionAction;
import com.placetopay.payments.domain.repository.TransactionActionPort;
import com.placetopay.payments.domain.repository.TransactionPort;
import com.placetopay.payments.infrastructure.config.PaymentMetrics;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Set;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * Use case for performing transaction actions via the PlacetoPay API.
 *
 * <p>Supports five actions on existing payment transactions:
 * <ul>
 *   <li>{@code reverse} — reverse an approved payment
 *   <li>{@code checkout} — capture a preauthorized (checkin) transaction
 *   <li>{@code reauthorization} — adjust the held amount on a preauthorized transaction
 *   <li>{@code confirm} — confirm a transaction in PENDING_CONFIRMATION state
 *   <li>{@code cancel} — cancel a transaction in PENDING_CONFIRMATION state
 * </ul>
 *
 * <p>Flow: find local transaction by internalReference → call gateway → persist TransactionAction
 * → return result.
 *
 * @see <a href="https://docs.placetopay.dev/en/checkout/api/reference/payment">PlacetoPay
 *     Transaction Actions</a>
 */
@Service
public class TransactionActionUseCase {

  private static final Logger log = LoggerFactory.getLogger(TransactionActionUseCase.class);

  /** Actions that require an amount (currency + total). */
  private static final Set<String> ACTIONS_REQUIRING_AMOUNT =
      Set.of("checkout", "reauthorization");

  /** All valid transaction actions. */
  private static final Set<String> VALID_ACTIONS =
      Set.of("reverse", "checkout", "reauthorization", "confirm", "cancel");

  private final TransactionPort transactionPort;
  private final TransactionActionPort transactionActionPort;
  private final CheckoutGateway checkoutGateway;
  private final EventPublisherPort eventPublisher;
  private final PaymentMetrics paymentMetrics;

  public TransactionActionUseCase(
      TransactionPort transactionPort,
      TransactionActionPort transactionActionPort,
      CheckoutGateway checkoutGateway,
      EventPublisherPort eventPublisher,
      PaymentMetrics paymentMetrics) {
    this.transactionPort = transactionPort;
    this.transactionActionPort = transactionActionPort;
    this.checkoutGateway = checkoutGateway;
    this.eventPublisher = eventPublisher;
    this.paymentMetrics = paymentMetrics;
  }

  /**
   * Executes a transaction action.
   *
   * @param internalReference PlacetoPay internal transaction reference
   * @param action the action to perform (reverse, checkout, reauthorization, confirm, cancel)
   * @param amountCurrency currency code, required for checkout and reauthorization
   * @param amountTotal total amount, required for checkout and reauthorization
   * @return the result of the transaction action
   * @throws TransactionNotFoundException if no transaction exists with the given internalReference
   * @throws TransactionActionException if the gateway rejects the action
   * @throws IllegalArgumentException if the action is invalid or required amount is missing
   */
  public TransactionActionResult execute(
      Long internalReference, String action, String amountCurrency, BigDecimal amountTotal) {

    validateAction(action, amountCurrency, amountTotal);

    Transaction transaction =
        transactionPort
            .findByInternalReference(internalReference)
            .orElseThrow(() -> new TransactionNotFoundException(internalReference));

    log.info(
        "Performing transaction action: action={}, internalReference={}, transactionId={}",
        action,
        internalReference,
        transaction.id());

    TransactionActionRequest gatewayRequest =
        new TransactionActionRequest(internalReference, action, amountCurrency, amountTotal);

    CheckoutGateway.TransactionActionResult gatewayResult =
        checkoutGateway.performTransactionAction(gatewayRequest);

    if (gatewayResult.status() == null
        || "FAILED".equalsIgnoreCase(gatewayResult.status())) {
      log.warn(
          "Transaction action failed: action={}, internalReference={}, status={}, reason={}",
          action,
          internalReference,
          gatewayResult.status(),
          gatewayResult.reason());
      throw new TransactionActionException(
          action, gatewayResult.reason(), gatewayResult.message());
    }

    OffsetDateTime statusDate = parseStatusDate(gatewayResult.statusDate());

    TransactionAction actionRecord =
        TransactionAction.create(
            transaction.id(),
            internalReference,
            action,
            gatewayResult.amountCurrency(),
            gatewayResult.amountTotal(),
            gatewayResult.status(),
            gatewayResult.reason(),
            gatewayResult.message(),
            statusDate,
            gatewayResult.authorization(),
            gatewayResult.rawRequest(),
            gatewayResult.rawResponse());

    TransactionAction saved = transactionActionPort.save(actionRecord);

    log.info(
        "Transaction action persisted: action={}, internalReference={}, actionId={}, status={}",
        action,
        internalReference,
        saved.id(),
        saved.status());

    publishTransactionActionEvent(saved, action);

    paymentMetrics.recordTransactionAction(action, saved.status());

    return new TransactionActionResult(
        saved.id(),
        saved.paymentTransactionId(),
        saved.internalReference(),
        saved.action(),
        saved.status(),
        saved.statusReason(),
        saved.statusMessage(),
        saved.statusDate(),
        saved.authorization(),
        saved.amountCurrency(),
        saved.amountTotal(),
        saved.createdAt());
  }

  /**
   * Validates the action and amount requirements.
   *
   * @param action the action to validate
   * @param amountCurrency currency code
   * @param amountTotal total amount
   * @throws IllegalArgumentException if the action is invalid or amount is missing when required
   */
  private void validateAction(String action, String amountCurrency, BigDecimal amountTotal) {
    if (action == null || action.isBlank()) {
      throw new IllegalArgumentException("Action is required");
    }
    String normalized = action.toLowerCase();
    if (!VALID_ACTIONS.contains(normalized)) {
      throw new IllegalArgumentException(
          "Invalid action: " + action + ". Valid actions: " + VALID_ACTIONS);
    }
    if (ACTIONS_REQUIRING_AMOUNT.contains(normalized)) {
      if (amountCurrency == null || amountCurrency.isBlank()) {
        throw new IllegalArgumentException(
            "Amount currency is required for action: " + action);
      }
      if (amountTotal == null || amountTotal.compareTo(BigDecimal.ZERO) < 0) {
        throw new IllegalArgumentException(
            "Amount total must be a non-negative value for action: " + action);
      }
    }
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
   * Publishes a domain event for reverse and checkout actions.
   *
   * <p>{@code reverse} → {@code TransactionReversed}
   * <p>{@code checkout} → {@code RefundProcessed}
   *
   * <p>Other actions (reauthorization, confirm, cancel) are not published as domain
   * events in this iteration.
   *
   * @param actionRecord the persisted transaction action record
   * @param action the action type (lowercase)
   */
  private void publishTransactionActionEvent(TransactionAction actionRecord, String action) {
    String eventType = null;
    String normalized = action.toLowerCase();
    if ("reverse".equals(normalized)) {
      eventType = "TransactionReversed";
    } else if ("checkout".equals(normalized)) {
      eventType = "RefundProcessed";
    }

    if (eventType != null) {
      String payload =
          EventPayload.of(
              "internalReference", actionRecord.internalReference(),
              "actionId", actionRecord.id(),
              "status", actionRecord.status() != null ? actionRecord.status() : "",
              "action", normalized);
      try {
        eventPublisher.publish(
            DomainEvent.create(
                eventType, actionRecord.id(), "Transaction", payload));
      } catch (RuntimeException e) {
        log.warn(
            "Failed to publish {} event for action {}: {}",
            eventType,
            actionRecord.id(),
            e.getMessage());
      }
    }
  }
}
