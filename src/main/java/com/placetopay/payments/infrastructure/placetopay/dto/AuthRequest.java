package com.placetopay.payments.infrastructure.placetopay.dto;

/**
 * Minimal request body containing only the auth object.
 * Used for query and cancel session endpoints.
 *
 * @param auth WSSE authentication object
 */
public record AuthRequest(PlacetoPayAuth auth) {}
