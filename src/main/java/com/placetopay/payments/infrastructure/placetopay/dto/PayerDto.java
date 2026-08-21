package com.placetopay.payments.infrastructure.placetopay.dto;

/**
 * Payer information for a collect request.
 *
 * <p>Represents the person being charged when using a tokenized payment method.
 * All fields are optional but recommended for fraud prevention.
 *
 * @param document     identity document number
 * @param documentType document type code (e.g. "CC", "CE", "NIT", "PASSPORT")
 * @param name         given name
 * @param surname      family name
 * @param email        email address
 * @param mobile       mobile phone number
 *
 * @see <a href="https://docs.placetopay.dev/en/checkout/api/reference/token#charge-using-token">PlacetoPay Collect</a>
 */
public record PayerDto(
    String document,
    String documentType,
    String name,
    String surname,
    String email,
    String mobile) {}
