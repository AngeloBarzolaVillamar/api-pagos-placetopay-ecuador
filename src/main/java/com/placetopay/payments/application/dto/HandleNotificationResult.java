package com.placetopay.payments.application.dto;

/**
 * Result of processing a PlacetoPay webhook notification.
 *
 * @param requestId PlacetoPay session identifier from the notification
 * @param reference merchant business reference from the notification
 * @param status status code from the notification
 * @param processed whether the session was found and updated in the local database
 * @param sessionStatus the updated session status, or null if not processed
 */
public record HandleNotificationResult(
    Long requestId,
    String reference,
    String status,
    boolean processed,
    String sessionStatus) {}
