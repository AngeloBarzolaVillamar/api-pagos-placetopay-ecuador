package com.placetopay.payments.application.dto;

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * Result of collecting a charge using a tokenized payment method.
 *
 * @param id                 unique identifier of the persisted TokenCollect record
 * @param paymentSubscriptionId the subscription whose token was used
 * @param requestId          PlacetoPay collect/session identifier
 * @param reference          merchant reference for this collect
 * @param status             collect status (APPROVED, PENDING, REJECTED, FAILED)
 * @param statusReason       reason code from the gateway
 * @param statusMessage      human-readable status message
 * @param statusDate         date-time of the status from the gateway
 * @param internalReference  PlacetoPay internal transaction reference
 * @param authorization      authorization code from the gateway, or null
 * @param receipt            receipt number from the gateway, or null
 * @param franchise          franchise code (e.g. "visa"), or null
 * @param paymentMethod      payment method used (e.g. "card"), or null
 * @param currency           currency code of the charge
 * @param amountTotal        total amount charged
 * @param createdAt          date-time when the collect was persisted locally
 */
public record CollectWithTokenResult(
    UUID id,
    UUID paymentSubscriptionId,
    Long requestId,
    String reference,
    String status,
    String statusReason,
    String statusMessage,
    OffsetDateTime statusDate,
    Long internalReference,
    String authorization,
    String receipt,
    String franchise,
    String paymentMethod,
    String currency,
    java.math.BigDecimal amountTotal,
    OffsetDateTime createdAt) {}
