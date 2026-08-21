package com.placetopay.payments.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * API response for POST /api/v1/payments/autopays/{reference}/cancel.
 *
 * @param id            internal autopay UUID
 * @param autopayId     PlacetoPay autopay identifier (UUID string)
 * @param reference     merchant reference
 * @param status        updated autopay status (CANCELLED)
 * @param statusReason  status reason code from the gateway
 * @param statusMessage status message from the gateway
 * @param statusDate    date-time of the status change
 * @param cancelReason  gateway operation reason code
 * @param cancelMessage gateway operation message
 */
@Schema(
    name = "CancelAutopayResponse",
    description = "Result of cancelling an autopay via the PlacetoPay AutoPay API")
public record CancelAutopayApiResponse(
    UUID id,
    String autopayId,
    String reference,
    String status,
    String statusReason,
    String statusMessage,
    OffsetDateTime statusDate,
    String cancelReason,
    String cancelMessage) {}
