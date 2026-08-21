package com.placetopay.payments.infrastructure.placetopay.dto;

import java.util.List;

/**
 * Payment details for a create session request.
 *
 * @param reference     merchant reference (unique per session)
 * @param description   payment description shown to the payer
 * @param amount        currency and total amount
 * @param allowPartial  whether partial payments are allowed
 * @param subscribe     whether to tokenize the payment method for future use
 * @param recurring     recurring payment configuration (optional)
 * @param dispersion    dispersion (split-payment) entries (optional)
 */
public record PaymentRequest(
    String reference,
    String description,
    PlacetoPayAmount amount,
    Boolean allowPartial,
    Boolean subscribe,
    RecurringRequest recurring,
    List<DispersionRequest> dispersion) {}
