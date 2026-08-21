package com.placetopay.payments.infrastructure.placetopay.dto;

/**
 * Full request body for POST /api/session (create session).
 *
 * <p>The {@code auth} field is set by {@link com.placetopay.payments.infrastructure.placetopay.PlacetoPayClient}
 * before sending — callers should leave it as {@code null}.
 *
 * @param auth        WSSE authentication (set by client)
 * @param payment     payment details
 * @param expiration  ISO 8601 date-time when the session expires
 * @param returnUrl   URL to redirect the payer after completing the checkout
 * @param cancelUrl   URL to redirect the payer if they cancel (optional)
 * @param ipAddress   IP address of the payer
 * @param userAgent   user agent of the payer's browser
 * @param locale      locale for the checkout page (e.g. "es_EC")
 * @param skipResult  whether to skip the result page
 * @param noBuyerFill whether to skip pre-filling buyer data
 * @param type        session type (e.g. "checkin" for preauthorization)
 * @param subscription subscription details (optional, null for non-subscription sessions)
 *
 * @see <a href="https://docs.placetopay.dev/en/checkout/api/reference/session#create-a-session">PlacetoPay Create Session</a>
 */
public record CreateSessionRequest(
    PlacetoPayAuth auth,
    PaymentRequest payment,
    String expiration,
    String returnUrl,
    String cancelUrl,
    String ipAddress,
    String userAgent,
    String locale,
    Boolean skipResult,
    Boolean noBuyerFill,
    String type,
    SubscriptionRequestDto subscription) {}
