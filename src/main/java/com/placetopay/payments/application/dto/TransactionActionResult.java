package com.placetopay.payments.application.dto;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * Result of performing a transaction action (reverse, checkout, reauthorization, confirm, cancel).
 *
 * @param id unique identifier of the persisted TransactionAction record
 * @param paymentTransactionId local payment transaction identifier
 * @param internalReference PlacetoPay internal transaction reference
 * @param action the action performed (reverse, checkout, reauthorization, confirm, cancel)
 * @param status status code returned by the gateway (APPROVED, REJECTED, FAILED, OK)
 * @param statusReason reason code from the gateway
 * @param statusMessage human-readable status message
 * @param statusDate date-time of the status from the gateway
 * @param authorization authorization code from the gateway, or null
 * @param amountCurrency currency code of the action amount, or null
 * @param amountTotal total amount of the action, or null
 * @param createdAt date-time when the action was persisted locally
 */
public record TransactionActionResult(
    UUID id,
    UUID paymentTransactionId,
    Long internalReference,
    String action,
    String status,
    String statusReason,
    String statusMessage,
    OffsetDateTime statusDate,
    String authorization,
    String amountCurrency,
    BigDecimal amountTotal,
    OffsetDateTime createdAt) {}
