package com.placetopay.payments.api;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import java.math.BigDecimal;

/**
 * Request body for transaction action endpoints.
 *
 * <p>Amount fields are required for {@code checkout} and {@code reauthorization} actions.
 * For {@code reverse}, {@code confirm}, and {@code cancel}, the body is optional.
 *
 * @param amountCurrency ISO 4217 currency code (e.g. USD)
 * @param amountTotal total amount to collect or adjust
 */
public record TransactionActionApiRequest(
    @NotBlank(message = "amountCurrency is required for checkout and reauthorization")
        @Pattern(regexp = "^[A-Z]{3}$", message = "amountCurrency must be a 3-letter ISO code")
        String amountCurrency,
    @DecimalMin(value = "0", message = "amountTotal must be a non-negative value")
        BigDecimal amountTotal) {}
