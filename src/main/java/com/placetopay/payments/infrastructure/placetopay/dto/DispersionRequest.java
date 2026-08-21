package com.placetopay.payments.infrastructure.placetopay.dto;

import java.math.BigDecimal;

/**
 * Dispersion entry for the PlacetoPay API payment request.
 *
 * @param agreement     agreement identifier
 * @param agreementType type of agreement (e.g. "MERCHANT")
 * @param amount        currency and total to disperse
 *
 * @see <a href="https://docs.placetopay.dev/en/checkout/api/reference/session#create-a-session">PlacetoPay Create Session</a>
 */
public record DispersionRequest(
    String agreement,
    String agreementType,
    PlacetoPayAmount amount) {}
