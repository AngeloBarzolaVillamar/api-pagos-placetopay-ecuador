package com.placetopay.payments.infrastructure.placetopay.dto;

/**
 * Full request body for POST /api/collect (charge using token).
 *
 * <p>The {@code auth} field is set by {@link com.placetopay.payments.infrastructure.placetopay.PlacetoPayClient}
 * before sending — callers should leave it as {@code null}.
 *
 * @param auth       WSSE authentication (set by client)
 * @param locale     locale for the transaction (e.g. "es_EC")
 * @param payer      payer information
 * @param payment    payment details (reference, description, amount)
 * @param instrument instrument containing the subscription token
 * @param expiration ISO 8601 date-time when the collect request expires
 * @param returnUrl  URL to redirect after completion (optional for collect)
 * @param ipAddress  IP address of the payer
 * @param userAgent  user agent of the payer's client
 *
 * @see <a href="https://docs.placetopay.dev/en/checkout/api/reference/token#charge-using-token">PlacetoPay Collect</a>
 */
public record CollectRequest(
    PlacetoPayAuth auth,
    String locale,
    PayerDto payer,
    PaymentRequest payment,
    InstrumentTokenRequest instrument,
    String expiration,
    String returnUrl,
    String ipAddress,
    String userAgent) {}
