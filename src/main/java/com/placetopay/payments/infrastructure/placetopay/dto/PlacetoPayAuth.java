package com.placetopay.payments.infrastructure.placetopay.dto;

/**
 * PlacetoPay WSSE authentication object sent in every API request.
 *
 * @param login    site identifier (public)
 * @param tranKey  Base64(SHA-256(nonceRaw + seed + secretKey))
 * @param nonce    Base64-encoded random bytes
 * @param seed     ISO 8601 date-time with timezone
 *
 * @see <a href="https://docs.placetopay.dev/en/checkout/authentication">PlacetoPay Authentication</a>
 */
public record PlacetoPayAuth(String login, String tranKey, String nonce, String seed) {}
