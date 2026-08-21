package com.placetopay.payments.domain.gateway;

import com.placetopay.payments.domain.model.PaymentSession;
import java.math.BigDecimal;

/**
 * Domain port for the PlacetoPay checkout gateway.
 *
 * <p>Abstracts the PlacetoPay API so use cases depend on this interface,
 * not on the concrete HTTP client in infrastructure.
 */
public interface CheckoutGateway {

  /**
   * Result of creating a session in the checkout gateway.
   *
   * @param requestId the gateway session identifier
   * @param processUrl URL to redirect the payer for checkout
   * @param status status code returned by the gateway (e.g. "OK", "FAILED")
   * @param reason reason code (e.g. "00", "PC")
   * @param message human-readable status message
   */
  record CreateSessionResult(
      Long requestId,
      String processUrl,
      String status,
      String reason,
      String message,
      String rawRequest,
      String rawResponse) {}

  /**
   * Result of querying a session status from the checkout gateway.
   *
   * @param status the session status (PENDING, APPROVED, REJECTED, FAILED)
   * @param reason reason code from the gateway
   * @param message human-readable status message
   * @param statusDate ISO 8601 date-time of the status update
   * @param paymentMethod payment method used (e.g. "visa"), or null if not available
   * @param subscription subscription query result if the session has a subscription, null otherwise
   */
  record QuerySessionResult(
      String status,
      String reason,
      String message,
      String statusDate,
      String paymentMethod,
      SubscriptionQueryResult subscription) {}

  /**
   * Subscription information returned when querying a session with a subscription.
   *
   * @param status subscription status (OK, PENDING, REJECTED, FAILED)
   * @param type subscription type (always "token" for tokenized cards)
   * @param token full token string for server-side charges
   * @param subtoken short token for client-side display charges
   * @param franchise franchise code (e.g. "visa", "PS_VS")
   * @param franchiseName display name of the franchise (e.g. "Visa")
   * @param issuerName card issuer name
   * @param lastDigits last 4 digits of the card
   * @param validUntil card expiration date (ISO 8601)
   * @param installments installments configuration (optional)
   * @param instrumentData raw JSON instrument data from PlacetoPay response
   */
  record SubscriptionQueryResult(
      String status,
      String type,
      String token,
      String subtoken,
      String franchise,
      String franchiseName,
      String issuerName,
      String lastDigits,
      String validUntil,
      String installments,
      String instrumentData) {}

  /**
   * Creates a checkout session in the gateway.
   *
   * @param session the domain session to create
   * @return the gateway response with requestId and processUrl
   */
  CreateSessionResult createSession(PaymentSession session);

  /**
   * Result of cancelling a session in the checkout gateway.
   *
   * @param status the cancel operation status (OK, FAILED)
   * @param reason reason code from the gateway operation
   * @param message human-readable status message from the operation
   * @param sessionStatus the updated session status after cancellation (e.g. REJECTED)
   * @param sessionStatusDate ISO 8601 date-time of the session status update
   * @param sessionReason reason code for the session status change (e.g. MC)
   * @param sessionMessage human-readable message for the session status change
   */
  record CancelSessionResult(
      String status,
      String reason,
      String message,
      String sessionStatus,
      String sessionStatusDate,
      String sessionReason,
      String sessionMessage) {}

  /**
   * Queries the current status of a session from the gateway.
   *
   * @param requestId the PlacetoPay session identifier
   * @return the gateway response with current status
   */
  QuerySessionResult querySessionStatus(long requestId);

  /**
   * Cancels a pending session in the gateway.
   *
   * @param requestId the PlacetoPay session identifier
   * @return the gateway response with the cancel operation status and updated session status
   */
  CancelSessionResult cancelSession(long requestId);

  /**
   * Request for performing a transaction action via the gateway.
   *
   * @param internalReference PlacetoPay internal transaction reference
   * @param action type of operation: reverse, checkout, reauthorization, confirm, cancel
   * @param amountCurrency currency code (e.g. USD), required for checkout and reauthorization
   * @param amountTotal total amount, required for checkout and reauthorization
   */
  record TransactionActionRequest(
      Long internalReference,
      String action,
      String amountCurrency,
      BigDecimal amountTotal) {}

  /**
   * Result of performing a transaction action via the gateway.
   *
   * @param status status code returned by the gateway (OK, APPROVED, FAILED, REJECTED)
   * @param reason reason code from the gateway
   * @param message human-readable status message
   * @param statusDate ISO 8601 date-time of the status
   * @param internalReference PlacetoPay internal transaction reference
   * @param authorization authorization code from the gateway, or null
   * @param amountCurrency currency code of the action amount, or null
   * @param amountTotal total amount of the action, or null
   * @param rawRequest raw JSON request sent to the gateway (for audit)
   * @param rawResponse raw JSON response received from the gateway (for audit)
   */
  record TransactionActionResult(
      String status,
      String reason,
      String message,
      String statusDate,
      Long internalReference,
      String authorization,
      String amountCurrency,
      BigDecimal amountTotal,
      String rawRequest,
      String rawResponse) {}

  /**
   * Performs a transaction action (reverse, checkout, reauthorization, confirm, cancel) via the
   * PlacetoPay API.
   *
   * @param request the transaction action request
   * @return the gateway response with the action result
   * @see <a href="https://docs.placetopay.dev/en/checkout/api/reference/payment">PlacetoPay
   *     Transaction Actions</a>
   */
  TransactionActionResult performTransactionAction(TransactionActionRequest request);

  /**
   * Request for charging a tokenized payment method (collect with token).
   *
   * @param token       the subscription token string to charge
   * @param reference   merchant reference for this collect
   * @param description human-readable description of the collect
   * @param currency    ISO 4217 currency code (e.g. "USD")
   * @param amountTotal total amount to charge
   * @param payerName   payer given name (optional)
   * @param payerSurname payer family name (optional)
   * @param payerEmail  payer email (optional)
   * @param payerMobile payer mobile phone (optional)
   * @param payerDocument payer identity document number (optional)
   * @param payerDocumentType payer document type code (optional)
   * @param expiration  ISO 8601 date-time when the collect request expires
   * @param returnUrl   URL to redirect after completion (optional for collect)
   * @param ipAddress   IP address of the payer
   * @param userAgent   user agent of the payer's client
   * @param locale      locale for the transaction (e.g. "es_EC")
   */
  record CollectWithTokenRequest(
      String token,
      String reference,
      String description,
      String currency,
      java.math.BigDecimal amountTotal,
      String payerName,
      String payerSurname,
      String payerEmail,
      String payerMobile,
      String payerDocument,
      String payerDocumentType,
      String expiration,
      String returnUrl,
      String ipAddress,
      String userAgent,
      String locale) {}

  /**
   * Result of charging a tokenized payment method via the gateway.
   *
   * @param requestId         PlacetoPay collect/session identifier
   * @param status            collect status (APPROVED, PENDING, REJECTED, FAILED)
   * @param reason            reason code from the gateway
   * @param message           human-readable status message
   * @param statusDate        ISO 8601 date-time of the status
   * @param internalReference PlacetoPay internal transaction reference
   * @param authorization     authorization code from the gateway, or null
   * @param receipt           receipt number from the gateway, or null
   * @param franchise         franchise code (e.g. "visa"), or null
   * @param paymentMethod     payment method used (e.g. "card"), or null
   * @param rawRequest        raw JSON request sent to the gateway (for audit)
   * @param rawResponse       raw JSON response received from the gateway (for audit)
   */
  record CollectWithTokenResult(
      Long requestId,
      String status,
      String reason,
      String message,
      String statusDate,
      Long internalReference,
      String authorization,
      String receipt,
      String franchise,
      String paymentMethod,
      String rawRequest,
      String rawResponse) {}

  /**
   * Charges a tokenized payment method without user interaction.
   *
   * <p>Calls POST /api/collect on the PlacetoPay API using the subscription token
   * to perform a server-to-server charge.
   *
   * @param request the collect with token request
   * @return the gateway response with the collect result
   * @see <a href="https://docs.placetopay.dev/en/checkout/api/reference/token#charge-using-token">PlacetoPay Collect</a>
   */
  CollectWithTokenResult collectWithToken(CollectWithTokenRequest request);

  /**
   * Request for invalidating a tokenized payment method.
   *
   * @param token  the subscription token string to invalidate
   * @param locale locale for the request (e.g. "es_EC")
   */
  record InvalidateTokenRequest(String token, String locale) {}

  /**
   * Result of invalidating a tokenized payment method via the gateway.
   *
   * @param status       invalidation status (APPROVED, FAILED)
   * @param reason       reason code from the gateway
   * @param message      human-readable status message
   * @param statusDate   ISO 8601 date-time of the status
   * @param rawRequest   raw JSON request sent to the gateway (for audit)
   * @param rawResponse  raw JSON response received from the gateway (for audit)
   */
  record InvalidateTokenResult(
      String status,
      String reason,
      String message,
      String statusDate,
      String rawRequest,
      String rawResponse) {}

  /**
   * Invalidates a tokenized payment method so it can no longer be used for charges.
   *
   * <p>Calls POST /api/instrument/invalidate on the PlacetoPay API to invalidate
   * an existing site token. After this, the token or subtoken will no longer be usable.
   *
   * @param request the invalidation request with the token to invalidate
   * @return the gateway response with the invalidation result
   * @see <a href="https://docs.placetopay.dev/en/checkout/api/reference/token#invalidate-token">PlacetoPay Invalidate Token</a>
   */
  InvalidateTokenResult invalidateToken(InvalidateTokenRequest request);
}
