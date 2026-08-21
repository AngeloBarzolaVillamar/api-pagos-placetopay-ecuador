package com.placetopay.payments.infrastructure.placetopay.dto;

/**
 * Full request body for POST /autopay/session (create autopay session).
 *
 * <p>The {@code auth} field is set by {@link com.placetopay.payments.infrastructure.placetopay.PlacetoPayAutopayClient}
 * before sending — callers should leave it as {@code null}.
 *
 * @param auth        WSSE authentication (set by client)
 * @param type        session type, always {@code "autopay"} for autopay sessions
 * @param autopay     autopay configuration (action, reference, recurring, amount)
 * @param returnUrl   URL to redirect the payer after authorization
 * @param cancelUrl   URL to redirect the payer on cancel (optional)
 * @param ipAddress   IP address of the payer
 * @param userAgent   user agent of the payer's browser
 * @param locale      locale for the checkout page (e.g. "es_EC")
 * @param skipResult  whether to skip the result page (optional)
 * @param noBuyerFill whether to skip pre-filling buyer data (optional)
 *
 * @see <a href="https://docs.placetopay.dev/en/autopay/api/session">PlacetoPay AutoPay Session API</a>
 */
public record AutopaySessionRequest(
    PlacetoPayAuth auth,
    String type,
    AutopayRequestDto autopay,
    String returnUrl,
    String cancelUrl,
    String ipAddress,
    String userAgent,
    String locale,
    Boolean skipResult,
    Boolean noBuyerFill) {}
