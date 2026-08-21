package com.placetopay.payments.infrastructure.placetopay.dto;

/**
 * Name-value pair used in PlacetoPay subscription instrument arrays.
 *
 * <p>PlacetoPay returns the tokenized payment method data as a list of
 * name-value pairs (e.g. token, subtoken, franchise, franchiseName,
 * issuerName, lastDigits, validUntil, installments).
 *
 * @param keyword the field name (e.g. "token", "subtoken", "franchise")
 * @param value the field value (e.g. the token string, "visa", "1111")
 * @param displayOn display location (e.g. "none")
 */
public record NameValuePairDto(
    String keyword,
    String value,
    String displayOn) {}
