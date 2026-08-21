package com.placetopay.payments.infrastructure.placetopay.dto;

/**
 * Request DTO for the PlacetoPay AutoPay cancel endpoint ({@code POST /autopay/cancel}).
 *
 * @param auth   authentication structure (WSSE UsernameToken)
 * @param id     PlacetoPay autopay identifier (UUID string)
 * @param locale locale for the request (e.g. "es_EC")
 * @see <a href="https://docs.placetopay.dev/en/autopay/api/cancel/">PlacetoPay AutoPay Cancel API</a>
 */
public record AutopayCancelRequest(PlacetoPayAuth auth, String id, String locale) {}
