package com.placetopay.payments.infrastructure.placetopay.dto;

/**
 * Request body for POST /api/transaction (transaction actions).
 *
 * <p>Used to perform preauthorization operations: {@code checkout}, {@code reauthorization},
 * {@code reverse}, {@code confirm}, and {@code cancel}.
 *
 * @param auth WSSE authentication object
 * @param internalReference unique PlacetoPay internal transaction reference
 * @param action type of operation: checkout, reauthorization, reverse, confirm, cancel
 * @param amount amount to collect, required for checkout and reauthorization
 *
 * @see <a href="https://docs.placetopay.dev/en/checkout/api/reference/payment">PlacetoPay
 *     Transaction Actions</a>
 */
public record TransactionActionRequest(
    PlacetoPayAuth auth, Long internalReference, String action, PlacetoPayAmount amount) {}
