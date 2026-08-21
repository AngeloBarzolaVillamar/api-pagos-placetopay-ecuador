package com.placetopay.payments.infrastructure.placetopay.dto;

/**
 * Autopay configuration block for the PlacetoPay AutoPay API.
 *
 * @param action     action type: "CREATE" or "EDIT"
 * @param reference  merchant reference for the autopay
 * @param description description shown to the payer
 * @param dueDay     day of the month for charges (optional)
 * @param recurring  recurring payment configuration
 * @param amount     monetary amount (currency + total)
 *
 * @see <a href="https://docs.placetopay.dev/en/autopay/api/session">PlacetoPay AutoPay Session API</a>
 */
public record AutopayRequestDto(
    String action,
    String reference,
    String description,
    Integer dueDay,
    AutopayRecurringRequestDto recurring,
    PlacetoPayAmount amount) {}
