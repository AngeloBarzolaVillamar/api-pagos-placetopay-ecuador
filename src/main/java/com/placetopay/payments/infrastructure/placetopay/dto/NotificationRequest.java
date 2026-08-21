package com.placetopay.payments.infrastructure.placetopay.dto;

/**
 * Notification payload sent by PlacetoPay to the merchant webhook endpoint.
 *
 * <p>When a session reaches a terminal state, PlacetoPay sends a POST request
 * to the configured notification URL with this body.
 *
 * @param status    status structure with status code, reason, message and date
 * @param requestId PlacetoPay session identifier
 * @param reference merchant business reference
 * @param signature message signature to validate authenticity
 * @see <a href="https://docs.placetopay.dev/en/checkout/notification">PlacetoPay Notification</a>
 */
public record NotificationRequest(
    PlacetoPayStatus status, Long requestId, String reference, String signature) {}
