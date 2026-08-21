package com.placetopay.payments.application.dto;

import java.util.UUID;

/**
 * Result of creating an autopay session.
 *
 * @param id              local session UUID
 * @param requestId       PlacetoPay session identifier
 * @param reference       merchant reference
 * @param status          session status (PENDING)
 * @param processUrl      URL to redirect the payer for authorization
 * @param statusMessage   status message from PlacetoPay
 */
public record CreateAutopaySessionResult(
    UUID id,
    Long requestId,
    String reference,
    String status,
    String processUrl,
    String statusMessage) {}
