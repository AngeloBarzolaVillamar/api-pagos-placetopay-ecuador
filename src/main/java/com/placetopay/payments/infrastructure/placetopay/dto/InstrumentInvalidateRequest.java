package com.placetopay.payments.infrastructure.placetopay.dto;

/**
 * Full request body for POST /api/instrument/invalidate (invalidate token).
 *
 * <p>The {@code auth} field is set by {@link com.placetopay.payments.infrastructure.placetopay.PlacetoPayClient}
 * before sending — callers should leave it as {@code null}.
 *
 * @param auth       WSSE authentication (set by client)
 * @param locale     locale for the request (e.g. "es_EC")
 * @param instrument instrument containing the token to invalidate
 *
 * @see <a href="https://docs.placetopay.dev/en/checkout/api/reference/token#invalidate-token">PlacetoPay Invalidate Token</a>
 */
public record InstrumentInvalidateRequest(
    PlacetoPayAuth auth,
    String locale,
    InstrumentTokenRequest instrument) {}
