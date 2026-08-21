package com.placetopay.payments.infrastructure.placetopay.dto;

import java.math.BigDecimal;

/**
 * Currency-total pair used in payment amount details within query responses.
 *
 * @param currency ISO 4217 currency code
 * @param total    amount in that currency
 */
public record AmountCurrency(String currency, BigDecimal total) {}
