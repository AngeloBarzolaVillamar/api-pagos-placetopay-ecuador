package com.placetopay.payments.application;

import com.placetopay.payments.application.dto.InvalidateTokenResult;
import com.placetopay.payments.domain.gateway.CheckoutGateway;
import com.placetopay.payments.domain.gateway.CheckoutGateway.InvalidateTokenRequest;
import com.placetopay.payments.domain.model.Subscription;
import com.placetopay.payments.domain.repository.SubscriptionPort;
import java.time.OffsetDateTime;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * Use case for invalidating a tokenized payment method.
 *
 * <p>Invalidates an existing subscription token so it can no longer be used for charges.
 * Flow: find subscription by token → call gateway POST /api/instrument/invalidate →
 * update subscription status to INVALIDATED → return result.
 *
 * @see <a href="https://docs.placetopay.dev/en/checkout/api/reference/token#invalidate-token">PlacetoPay Invalidate Token</a>
 */
@Service
public class InvalidateTokenUseCase {

  private static final Logger log = LoggerFactory.getLogger(InvalidateTokenUseCase.class);

  private final SubscriptionPort subscriptionPort;
  private final CheckoutGateway checkoutGateway;

  public InvalidateTokenUseCase(
      SubscriptionPort subscriptionPort,
      CheckoutGateway checkoutGateway) {
    this.subscriptionPort = subscriptionPort;
    this.checkoutGateway = checkoutGateway;
  }

  /**
   * Executes a token invalidation.
   *
   * @param token  the subscription token to invalidate
   * @param locale locale for the request (e.g. "es_EC")
   * @return the result of the invalidation operation
   * @throws SubscriptionNotFoundException if no subscription exists with the given token
   * @throws InvalidateTokenException if the gateway rejects the invalidation request
   * @throws IllegalArgumentException if token is blank
   */
  public InvalidateTokenResult execute(String token, String locale) {
    if (token == null || token.isBlank()) {
      throw new IllegalArgumentException("Token is required");
    }

    Subscription subscription =
        subscriptionPort
            .findByToken(token)
            .orElseThrow(() -> new SubscriptionNotFoundException(token));

    log.info(
        "Invalidating token: token={}...{}, subscriptionId={}",
        token.substring(0, Math.min(6, token.length())),
        token.substring(Math.max(0, token.length() - 4)),
        subscription.id());

    InvalidateTokenRequest gatewayRequest = new InvalidateTokenRequest(token, locale);

    CheckoutGateway.InvalidateTokenResult gatewayResult =
        checkoutGateway.invalidateToken(gatewayRequest);

    if (gatewayResult.status() == null
        || "FAILED".equalsIgnoreCase(gatewayResult.status())) {
      String maskedToken =
          token.substring(0, Math.min(6, token.length()))
              + "..."
              + token.substring(Math.max(0, token.length() - 4));
      log.warn(
          "Token invalidation failed: token={}, status={}, reason={}",
          maskedToken,
          gatewayResult.status(),
          gatewayResult.reason());
      throw new InvalidateTokenException(
          gatewayResult.reason(), gatewayResult.message());
    }

    OffsetDateTime now = OffsetDateTime.now();
    Subscription invalidatedSubscription =
        subscription.withStatus(
            "INVALIDATED",
            gatewayResult.reason(),
            gatewayResult.message(),
            now);

    subscriptionPort.save(invalidatedSubscription);

    log.info(
        "Token invalidated successfully: subscriptionId={}, status={}",
        invalidatedSubscription.id(),
        invalidatedSubscription.status());

    return new InvalidateTokenResult(
        invalidatedSubscription.id(),
        token,
        gatewayResult.status(),
        gatewayResult.reason(),
        gatewayResult.message(),
        now.toString(),
        now);
  }
}
