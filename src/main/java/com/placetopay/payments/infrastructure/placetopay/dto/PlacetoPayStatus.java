package com.placetopay.payments.infrastructure.placetopay.dto;

/**
 * Status structure returned by PlacetoPay API in every response.
 *
 * @param status  status code (OK, APPROVED, REJECTED, PENDING, FAILED)
 * @param reason  reason code (e.g. "00", "PC", "MC")
 * @param message human-readable message
 * @param date    ISO 8601 date-time of the status
 */
public record PlacetoPayStatus(String status, String reason, String message, String date) {}
