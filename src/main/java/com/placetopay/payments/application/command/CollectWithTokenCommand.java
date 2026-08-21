package com.placetopay.payments.application.command;

import java.math.BigDecimal;

/**
 * Command for collecting a charge using a tokenized payment method.
 *
 * @param token       the subscription token string to charge
 * @param reference   merchant reference for this collect
 * @param description human-readable description of the collect
 * @param currency    ISO 4217 currency code (e.g. "USD")
 * @param amountTotal total amount to charge
 * @param payerName   payer given name (optional)
 * @param payerSurname payer family name (optional)
 * @param payerEmail  payer email (optional)
 * @param payerMobile payer mobile phone (optional)
 * @param payerDocument payer identity document number (optional)
 * @param payerDocumentType payer document type code (optional)
 * @param expiration  ISO 8601 date-time when the collect request expires
 * @param returnUrl   URL to redirect after completion (optional for collect)
 * @param ipAddress   IP address of the payer
 * @param userAgent   user agent of the payer's client
 * @param locale      locale for the transaction (e.g. "es_EC")
 */
public record CollectWithTokenCommand(
    String token,
    String reference,
    String description,
    String currency,
    BigDecimal amountTotal,
    String payerName,
    String payerSurname,
    String payerEmail,
    String payerMobile,
    String payerDocument,
    String payerDocumentType,
    String expiration,
    String returnUrl,
    String ipAddress,
    String userAgent,
    String locale) {}
