package com.placetopay.payments.api;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

/**
 * Request body for POST /api/v1/payments/collect.
 *
 * @param token       the subscription token to charge (required)
 * @param reference   merchant reference for this collect (required)
 * @param description human-readable description of the collect
 * @param currency    ISO 4217 currency code, 3 chars (required)
 * @param amount      total amount to charge, positive (required)
 * @param payerName   payer given name (optional)
 * @param payerSurname payer family name (optional)
 * @param payerEmail  payer email (optional)
 * @param payerMobile payer mobile phone (optional)
 * @param payerDocument payer identity document number (optional)
 * @param payerDocumentType payer document type code (optional)
 * @param expiration  ISO 8601 date-time when the collect request expires
 * @param returnUrl   URL to redirect after completion (optional for collect)
 * @param ipAddress   IP address of the payer (required)
 * @param userAgent   user agent of the payer's client (required)
 * @param locale      locale for the transaction (e.g. "es_EC")
 */
public record CollectWithTokenApiRequest(
    @NotBlank(message = "Token is required") String token,
    @NotBlank(message = "Reference is required") @Size(max = 64) String reference,
    String description,
    @NotBlank(message = "Currency is required") @Size(min = 3, max = 3) String currency,
    @NotNull(message = "Amount is required")
        @DecimalMin(value = "0.01", message = "Amount must be a positive value")
        BigDecimal amount,
    String payerName,
    String payerSurname,
    @Email(message = "Payer email must be a valid email address") String payerEmail,
    String payerMobile,
    String payerDocument,
    String payerDocumentType,
    String expiration,
    String returnUrl,
    @NotBlank(message = "IP address is required") String ipAddress,
    @NotBlank(message = "User agent is required") String userAgent,
    String locale) {}
