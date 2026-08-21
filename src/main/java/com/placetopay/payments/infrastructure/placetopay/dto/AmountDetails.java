package com.placetopay.payments.infrastructure.placetopay.dto;

import java.math.BigDecimal;

/**
 * Amount details in a query session payment response.
 * Contains the source currency/total, target currency/total, and conversion factor.
 *
 * @param from   source amount
 * @param to     target amount
 * @param factor conversion factor applied
 */
public record AmountDetails(AmountCurrency from, AmountCurrency to, BigDecimal factor) {}
