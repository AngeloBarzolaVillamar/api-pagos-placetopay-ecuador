package com.placetopay.payments.infrastructure.placetopay.dto;

/**
 * Subscription request sent to PlacetoPay in the create session request.
 *
 * @param reference unique business reference for the subscription
 * @param description subscription description shown to the payer
 * @see <a href="https://docs.placetopay.dev/en/checkout/create-session#subscription">PlacetoPay Subscription</a>
 */
public record SubscriptionRequestDto(String reference, String description) {}
