package com.placetopay.payments.infrastructure.placetopay.dto;

import java.math.BigDecimal;

/**
 * Amount structure for PlacetoPay payment requests.
 *
 * @param currency ISO 4217 currency code (e.g. "USD", "COP")
 * @param total    total amount to charge
 */
public record PlacetoPayAmount(String currency, BigDecimal total) {}
