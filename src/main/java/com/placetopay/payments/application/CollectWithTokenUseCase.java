package com.placetopay.payments.application;

import com.placetopay.payments.application.command.CollectWithTokenCommand;
import com.placetopay.payments.application.dto.CollectWithTokenResult;
import com.placetopay.payments.domain.gateway.CheckoutGateway;
import com.placetopay.payments.domain.gateway.CheckoutGateway.CollectWithTokenRequest;
import com.placetopay.payments.domain.model.Subscription;
import com.placetopay.payments.domain.model.TokenCollect;
import com.placetopay.payments.domain.repository.SubscriptionPort;
import com.placetopay.payments.domain.repository.TokenCollectPort;
import com.placetopay.payments.infrastructure.config.PaymentMetrics;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * Use case for charging a tokenized payment method (collect with token).
 *
 * <p>Performs a server-to-server charge using a previously tokenized payment method
 * (subscription token) without user interaction. Flow: find subscription by token →
 * call gateway POST /api/collect → persist TokenCollect → return result.
 *
 * @see <a href="https://docs.placetopay.dev/en/checkout/api/reference/token#charge-using-token">PlacetoPay Collect</a>
 */
@Service
public class CollectWithTokenUseCase {

  private static final Logger log = LoggerFactory.getLogger(CollectWithTokenUseCase.class);

  private final SubscriptionPort subscriptionPort;
  private final TokenCollectPort tokenCollectPort;
  private final CheckoutGateway checkoutGateway;
  private final PaymentMetrics paymentMetrics;

  public CollectWithTokenUseCase(
      SubscriptionPort subscriptionPort,
      TokenCollectPort tokenCollectPort,
      CheckoutGateway checkoutGateway,
      PaymentMetrics paymentMetrics) {
    this.subscriptionPort = subscriptionPort;
    this.tokenCollectPort = tokenCollectPort;
    this.checkoutGateway = checkoutGateway;
    this.paymentMetrics = paymentMetrics;
  }

  /**
   * Executes a collect with token charge.
   *
   * @param command the collect command with token, payment details, and payer info
   * @return the result of the collect operation
   * @throws SubscriptionNotFoundException if no subscription exists with the given token
   * @throws CollectWithTokenException if the gateway rejects the collect request
   * @throws IllegalArgumentException if required fields are missing
   */
  public CollectWithTokenResult execute(CollectWithTokenCommand command) {
    validateCommand(command);

    Subscription subscription =
        subscriptionPort
            .findByToken(command.token())
            .orElseThrow(() -> new SubscriptionNotFoundException(command.token()));

    log.info(
        "Collecting with token: token={}...{}, subscriptionId={}, reference={}",
        command.token().substring(0, Math.min(6, command.token().length())),
        command.token().substring(Math.max(0, command.token().length() - 4)),
        subscription.id(),
        command.reference());

    CollectWithTokenRequest gatewayRequest =
        new CollectWithTokenRequest(
            command.token(),
            command.reference(),
            command.description(),
            command.currency(),
            command.amountTotal(),
            command.payerName(),
            command.payerSurname(),
            command.payerEmail(),
            command.payerMobile(),
            command.payerDocument(),
            command.payerDocumentType(),
            command.expiration(),
            command.returnUrl(),
            command.ipAddress(),
            command.userAgent(),
            command.locale());

    CheckoutGateway.CollectWithTokenResult gatewayResult =
        checkoutGateway.collectWithToken(gatewayRequest);

    if (gatewayResult.status() == null
        || "FAILED".equalsIgnoreCase(gatewayResult.status())) {
      String maskedToken =
          command.token().substring(0, Math.min(6, command.token().length()))
              + "..."
              + command.token().substring(Math.max(0, command.token().length() - 4));
      log.warn(
          "Collect with token failed: token={}, status={}, reason={}",
          maskedToken,
          gatewayResult.status(),
          gatewayResult.reason());
      throw new CollectWithTokenException(
          gatewayResult.reason(), gatewayResult.message());
    }

    OffsetDateTime statusDate = parseStatusDate(gatewayResult.statusDate());

    String payerData = serializePayerData(command);

    TokenCollect tokenCollect =
        TokenCollect.create(
            subscription.id(),
            command.reference(),
            command.description(),
            command.currency(),
            command.amountTotal(),
            gatewayResult.status(),
            gatewayResult.reason(),
            gatewayResult.message(),
            statusDate,
            gatewayResult.internalReference(),
            gatewayResult.authorization(),
            gatewayResult.receipt(),
            gatewayResult.franchise(),
            gatewayResult.paymentMethod(),
            payerData,
            gatewayResult.rawRequest(),
            gatewayResult.rawResponse());

    TokenCollect saved = tokenCollectPort.save(tokenCollect);

    paymentMetrics.recordCollectWithToken(saved.status());

    log.info(
        "Collect with token persisted: tokenCollectId={}, internalReference={}, status={}",
        saved.id(),
        saved.internalReference(),
        saved.status());

    return new CollectWithTokenResult(
        saved.id(),
        saved.paymentSubscriptionId(),
        gatewayResult.requestId(),
        saved.reference(),
        saved.status(),
        saved.statusReason(),
        saved.statusMessage(),
        saved.statusDate(),
        saved.internalReference(),
        saved.authorization(),
        saved.receipt(),
        saved.franchise(),
        saved.paymentMethod(),
        saved.currency(),
        saved.amountTotal(),
        saved.createdAt());
  }

  private void validateCommand(CollectWithTokenCommand command) {
    if (command.token() == null || command.token().isBlank()) {
      throw new IllegalArgumentException("Token is required");
    }
    if (command.reference() == null || command.reference().isBlank()) {
      throw new IllegalArgumentException("Reference is required");
    }
    if (command.currency() == null || command.currency().isBlank()) {
      throw new IllegalArgumentException("Currency is required");
    }
    if (command.amountTotal() == null || command.amountTotal().compareTo(java.math.BigDecimal.ZERO) <= 0) {
      throw new IllegalArgumentException("Amount total must be a positive value");
    }
    if (command.ipAddress() == null || command.ipAddress().isBlank()) {
      throw new IllegalArgumentException("IP address is required");
    }
    if (command.userAgent() == null || command.userAgent().isBlank()) {
      throw new IllegalArgumentException("User agent is required");
    }
  }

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

  private String serializePayerData(CollectWithTokenCommand command) {
    if (command.payerName() == null
        && command.payerSurname() == null
        && command.payerEmail() == null
        && command.payerMobile() == null
        && command.payerDocument() == null
        && command.payerDocumentType() == null) {
      return null;
    }
    StringBuilder sb = new StringBuilder("{");
    appendIfNotNull(sb, "name", command.payerName());
    appendIfNotNull(sb, "surname", command.payerSurname());
    appendIfNotNull(sb, "email", command.payerEmail());
    appendIfNotNull(sb, "mobile", command.payerMobile());
    appendIfNotNull(sb, "document", command.payerDocument());
    appendIfNotNull(sb, "documentType", command.payerDocumentType());
    if (sb.length() > 1) {
      sb.setLength(sb.length() - 1);
    }
    sb.append("}");
    return sb.toString();
  }

  private void appendIfNotNull(StringBuilder sb, String key, String value) {
    if (value != null && !value.isBlank()) {
      String escaped = value.replace("\\", "\\\\").replace("\"", "\\\"");
      sb.append("\"").append(key).append("\":\"").append(escaped).append("\",");
    }
  }
}
