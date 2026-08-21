package com.placetopay.payments.domain.model;

/**
 * Value object representing a postal address.
 *
 * <p>Maps to the {@code address} structure within PlacetoPay buyer/payer/shipping objects.
 *
 * @param street     street address
 * @param city       city name
 * @param state      state or province
 * @param postalCode postal code
 * @param country    ISO 3166-1 alpha-2 country code (e.g. "CO", "EC")
 * @param phone      phone number
 */
public record Address(
    String street, String city, String state, String postalCode, String country, String phone) {}
