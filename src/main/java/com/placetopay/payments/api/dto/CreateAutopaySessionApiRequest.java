package com.placetopay.payments.api.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Request body for POST /api/v1/payments/autopays/sessions.
 *
 * <p>Creates a PlacetoPay AutoPay session — a session that allows the payer to
 * authorize automated recurring charges on their payment method.
 *
 * @param reference       merchant reference for the autopay (max 64 chars)
 * @param description     description shown to the payer
 * @param action          action type: "CREATE" or "EDIT"
 * @param dueDay          day of the month for charges (1-31, optional)
 * @param recurring       recurring payment configuration (required)
 * @param currency        ISO 4217 currency code (3 letters)
 * @param amount          total amount to charge
 * @param returnUrl       URL to redirect the payer after authorization
 * @param cancelUrl       URL to redirect the payer on cancel (optional)
 * @param ipAddress       IP address of the payer
 * @param userAgent       user agent of the payer's browser
 * @param locale          locale for the checkout page (e.g. "es_EC")
 *
 * @see <a href="https://docs.placetopay.dev/en/autopay/api/session">PlacetoPay AutoPay Session API</a>
 */
public record CreateAutopaySessionApiRequest(
    @NotBlank(message = "reference is required")
        @Size(max = 64, message = "reference must not exceed 64 characters")
        String reference,
    String description,
    @NotBlank(message = "action is required")
        @Pattern(regexp = "CREATE|EDIT", message = "action must be 'CREATE' or 'EDIT'")
        String action,
    @Pattern(
            regexp = "^[1-9]$|^1[0-9]$|^2[0-9]$|^3[01]$",
            message = "dueDay must be between 1 and 31")
        String dueDay,
    @NotNull(message = "recurring is required") @Valid RecurringRequest recurring,
    @NotBlank(message = "currency is required")
        @Size(min = 3, max = 3, message = "currency must be a 3-letter ISO code")
        String currency,
    @NotNull(message = "amount is required")
        @DecimalMin(value = "0", message = "amount must not be negative")
        BigDecimal amount,
    @NotBlank(message = "returnUrl is required") String returnUrl,
    String cancelUrl,
    @NotBlank(message = "ipAddress is required") String ipAddress,
    @NotBlank(message = "userAgent is required") String userAgent,
    String locale) {

  /**
   * Recurring configuration for the autopay.
   *
   * @param type           type of recurring charge: "FIXED", "TOTAL_BALANCE", or "MINIMUM_BALANCE"
   * @param periodicity    periodicity of charges: "D", "W", "M", or "Y"
   * @param interval       interval between charges
   * @param maxPeriods     maximum number of charge periods (optional)
   * @param startDate      date when the autopay starts
   * @param nextPayment    date of the next scheduled charge (optional)
   * @param dueDate        date when the autopay expires (optional)
   * @param notificationUrl URL where PlacetoPay sends autopay notifications
   */
  public record RecurringRequest(
      @NotBlank(message = "recurring.type is required")
          @Pattern(
              regexp = "FIXED|TOTAL_BALANCE|MINIMUM_BALANCE",
              message = "recurring.type must be 'FIXED', 'TOTAL_BALANCE', or 'MINIMUM_BALANCE'")
          String type,
      @NotBlank(message = "recurring.periodicity is required")
          @Pattern(
              regexp = "D|W|M|Y",
              message = "recurring.periodicity must be 'D', 'W', 'M', or 'Y'")
          String periodicity,
      @NotNull(message = "recurring.interval is required") Integer interval,
      Integer maxPeriods,
      @NotNull(message = "recurring.startDate is required") LocalDate startDate,
      LocalDate nextPayment,
      LocalDate dueDate,
      String notificationUrl) {}
}
