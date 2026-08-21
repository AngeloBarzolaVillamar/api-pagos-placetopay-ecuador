package com.placetopay.payments.application.dto;

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * Result DTO returned by {@link com.placetopay.payments.application.CancelAutopayUseCase}.
 *
 * @param id             the internal autopay UUID
 * @param autopayId      the PlacetoPay autopay identifier (UUID string)
 * @param reference      the merchant reference
 * @param status         the updated autopay status (e.g. "CANCELLED")
 * @param statusReason   the status reason from the gateway
 * @param statusMessage  the status message from the gateway
 * @param statusDate     the date-time of the status change
 * @param cancelReason   the gateway operation reason code
 * @param cancelMessage  the gateway operation message
 */
public record CancelAutopayResult(
    UUID id,
    String autopayId,
    String reference,
    String status,
    String statusReason,
    String statusMessage,
    OffsetDateTime statusDate,
    String cancelReason,
    String cancelMessage) {}
