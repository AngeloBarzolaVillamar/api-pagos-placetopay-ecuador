package com.placetopay.payments.infrastructure.placetopay.dto;

/**
 * Payment transaction details in a query session response.
 *
 * <p>PlacetoPay returns an array of payment attempts. The successful attempt
 * has {@code status.status = "APPROVED"}.
 *
 * @param status             transaction status
 * @param internalReference  PlacetoPay internal transaction reference
 * @param reference          merchant reference
 * @param paymentMethod      payment method used (e.g. "visa")
 * @param paymentMethodName  display name of the payment method
 * @param issuerName         card issuer name
 * @param franchise          franchise code (e.g. "PS_VS")
 * @param authorization      authorization code
 * @param receipt            receipt number
 * @param refunded           whether the transaction was refunded
 * @param amount             amount details with currency conversion
 *
 * @see <a href="https://docs.placetopay.dev/en/checkout/api/reference/session#query-a-session">PlacetoPay Query Session</a>
 */
public record PaymentInformation(
    PlacetoPayStatus status,
    Long internalReference,
    String reference,
    String paymentMethod,
    String paymentMethodName,
    String issuerName,
    String franchise,
    String authorization,
    String receipt,
    Boolean refunded,
    AmountDetails amount) {}
