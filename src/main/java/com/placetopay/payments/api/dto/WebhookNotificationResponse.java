package com.placetopay.payments.api.dto;

/**
 * Response body for POST /api/v1/payments/webhooks/placetopay.
 *
 * @param requestId PlacetoPay session identifier from the notification
 * @param reference merchant business reference from the notification
 * @param status status code from the notification
 * @param processed whether the session was found and updated
 * @param sessionStatus the updated session status, or null if not processed
 */
public record WebhookNotificationResponse(
    Long requestId,
    String reference,
    String status,
    boolean processed,
    String sessionStatus) {}
