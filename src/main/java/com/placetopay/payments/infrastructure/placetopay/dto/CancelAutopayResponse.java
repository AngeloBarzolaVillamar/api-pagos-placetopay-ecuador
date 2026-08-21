package com.placetopay.payments.infrastructure.placetopay.dto;

/**
 * Response DTO for the PlacetoPay AutoPay cancel endpoint ({@code POST /autopay/cancel}).
 *
 * @param status operation status from PlacetoPay
 * @param id     the cancelled autopay identifier (UUID string)
 * @see <a href="https://docs.placetopay.dev/en/autopay/api/cancel/">PlacetoPay AutoPay Cancel API</a>
 */
public record CancelAutopayResponse(PlacetoPayStatus status, String id) {}
