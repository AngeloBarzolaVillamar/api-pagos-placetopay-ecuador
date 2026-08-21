package com.placetopay.payments.domain.gateway;

import com.placetopay.payments.domain.model.AutopayRecurringConfig;
import com.placetopay.payments.domain.model.Money;
import java.util.Objects;

/**
 * Domain port for the PlacetoPay AutoPay gateway.
 *
 * <p>Abstracts the PlacetoPay AutoPay API ({@code POST /autopay/session})
 * so use cases depend on this interface, not on the concrete HTTP client.
 * The AutoPay API uses a different base URL and path than the checkout API.
 *
 * @see <a href="https://docs.placetopay.dev/en/autopay/api/session">PlacetoPay AutoPay Session API</a>
 */
public interface AutopayGateway {

  /**
   * Request to create an autopay session via the PlacetoPay AutoPay API.
   *
   * @param reference       merchant reference for the autopay
   * @param description     description shown to the payer
   * @param action          action type: {@code "CREATE"} or {@code "EDIT"}
   * @param dueDay          day of the month for charges (optional, null for recurring-based scheduling)
   * @param recurringConfig recurring payment configuration
   * @param amount          monetary amount (currency + total)
   * @param returnUrl       URL to redirect the payer after authorization
   * @param cancelUrl       URL to redirect the payer on cancel (optional)
   * @param ipAddress       IP address of the payer
   * @param userAgent       user agent of the payer's browser
   * @param locale          locale for the checkout page (e.g. "es_EC")
   */
  record CreateAutopaySessionRequest(
      String reference,
      String description,
      String action,
      Integer dueDay,
      AutopayRecurringConfig recurringConfig,
      Money amount,
      String returnUrl,
      String cancelUrl,
      String ipAddress,
      String userAgent,
      String locale) {

    public CreateAutopaySessionRequest {
      Objects.requireNonNull(reference, "reference must not be null");
      Objects.requireNonNull(action, "action must not be null");
      Objects.requireNonNull(recurringConfig, "recurringConfig must not be null");
      Objects.requireNonNull(amount, "amount must not be null");
      Objects.requireNonNull(returnUrl, "returnUrl must not be null");
      Objects.requireNonNull(ipAddress, "ipAddress must not be null");
      Objects.requireNonNull(userAgent, "userAgent must not be null");
    }
  }

  /**
   * Result from creating an autopay session.
   *
   * <p>Same response structure as the checkout session creation: PlacetoPay returns
   * a {@code requestId} and {@code processUrl} regardless of the session type.
   *
   * @param requestId  PlacetoPay session identifier
   * @param processUrl URL to redirect the payer for authorization
   * @param status     status string from PlacetoPay ("OK" or "FAILED")
   * @param reason     reason code from PlacetoPay
   * @param message    human-readable status message
   */
  record CreateAutopaySessionResult(
      Long requestId,
      String processUrl,
      String status,
      String reason,
      String message) {}

  /**
   * Request to cancel an autopay via the PlacetoPay AutoPay API.
   *
   * @param autopayId the PlacetoPay autopay identifier (UUID string)
   * @param locale    locale for the request (e.g. "es_EC")
   */
  record CancelAutopayRequest(String autopayId, String locale) {

    public CancelAutopayRequest {
      Objects.requireNonNull(autopayId, "autopayId must not be null");
    }
  }

  /**
   * Result from cancelling an autopay.
   *
   * @param status  operation status from PlacetoPay ("OK" or "FAILED")
   * @param reason  reason code from PlacetoPay
   * @param message human-readable status message
   * @param date    ISO 8601 date-time of the status
   * @param id      the cancelled autopay identifier (UUID string)
   */
  record CancelAutopayResult(
      String status,
      String reason,
      String message,
      String date,
      String id) {}

  /**
   * Creates a new autopay session via the PlacetoPay AutoPay API.
   *
   * @param request the autopay session creation request
   * @return the result containing requestId and processUrl
   */
  CreateAutopaySessionResult createAutopaySession(CreateAutopaySessionRequest request);

  /**
   * Cancels an autopay via the PlacetoPay AutoPay API.
   *
   * <p>Calls {@code POST /autopay/cancel} with the autopay identifier. Once cancelled,
   * the autopay cannot be reactivated.
   *
   * @param request the cancel request with the autopay identifier
   * @return the result containing the cancel operation status
   * @see <a href="https://docs.placetopay.dev/en/autopay/api/cancel/">PlacetoPay AutoPay Cancel API</a>
   */
  CancelAutopayResult cancelAutopay(CancelAutopayRequest request);
}
