package com.placetopay.payments.api.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.List;

/**
 * Request body for POST /api/v1/payments/sessions.
 *
 * @param reference unique business reference for the session
 * @param currency ISO 4217 currency code (3 letters)
 * @param amount total amount to charge (must be >= 0)
 * @param description payment description shown to the payer
 * @param allowPartial whether partial payments are allowed (optional, default false)
 * @param subscribe whether to tokenize the payment method for future charges (optional, default false)
 * @param recurring recurring payment configuration (optional, null for one-time payments)
 * @param dispersion dispersion (split-payment) entries (optional, null/empty for no dispersion)
 * @param returnUrl URL to redirect the payer after completing checkout
 * @param cancelUrl URL to redirect the payer if they cancel (optional)
 * @param ipAddress IP address of the payer
 * @param userAgent user agent of the payer's browser
 * @param locale locale for the checkout page (e.g. "es_EC")
 * @param type session type — {@code "checkin"} for preauthorization, null/absent for standard payment
 * @param subscription subscription details (optional, null for non-subscription sessions)
 */
public record CreateSessionApiRequest(
    @NotBlank(message = "reference is required")
        @Size(max = 64, message = "reference must not exceed 64 characters")
        String reference,
    @NotBlank(message = "currency is required")
        @Size(min = 3, max = 3, message = "currency must be a 3-letter ISO code")
        String currency,
    @NotNull(message = "amount is required")
        @DecimalMin(value = "0", message = "amount must not be negative")
        BigDecimal amount,
    String description,
    Boolean allowPartial,
    Boolean subscribe,
    @Valid RecurringRequest recurring,
    @Valid List<DispersionRequest> dispersion,
    @NotBlank(message = "returnUrl is required") String returnUrl,
    String cancelUrl,
    @NotBlank(message = "ipAddress is required") String ipAddress,
    @NotBlank(message = "userAgent is required") String userAgent,
    String locale,
    @Pattern(regexp = "checkin", message = "type must be 'checkin' if provided") String type,
    @Valid SubscriptionRequest subscription) {

  /**
   * Recurring payment configuration in the API request.
   *
   * @param periodicity recurrence unit: "D", "W", "M", "Y"
   * @param interval interval between charges (must be >= 1)
   * @param maxPeriods maximum number of charges (optional)
   * @param dueDate expiration date of the recurring plan (optional, ISO 8601 date)
   */
  public record RecurringRequest(
      @NotBlank(message = "recurring.periodicity is required") String periodicity,
      @NotNull(message = "recurring.interval is required")
          @Min(value = 1, message = "recurring.interval must be at least 1")
          Integer interval,
      @Min(value = 1, message = "recurring.maxPeriods must be at least 1") Integer maxPeriods,
      java.time.LocalDate dueDate) {}

  /**
   * Dispersion entry in the API request.
   *
   * @param agreement agreement identifier
   * @param agreementType type of agreement (e.g. "MERCHANT")
   * @param amount monetary amount to disperse
   */
  public record DispersionRequest(
      @NotBlank(message = "dispersion.agreement is required") String agreement,
      @NotBlank(message = "dispersion.agreementType is required") String agreementType,
      @NotNull(message = "dispersion.amount is required")
          @Valid
          DispersionAmountRequest amount) {}

  /**
   * Amount for a dispersion entry.
   *
   * @param currency ISO 4217 currency code
   * @param total amount to disperse
   */
  public record DispersionAmountRequest(
      @NotBlank(message = "dispersion.amount.currency is required") String currency,
      @NotNull(message = "dispersion.amount.total is required")
          @DecimalMin(value = "0", message = "dispersion.amount.total must not be negative")
          BigDecimal total) {}

  /**
   * Subscription details in the API request.
   *
   * <p>When present, the session is created as a subscription session that
   * tokenizes the payer's payment method for future charges.
   *
   * @param reference unique business reference for the subscription (required)
   * @param description subscription description shown to the payer (optional)
   */
  public record SubscriptionRequest(
      @NotBlank(message = "subscription.reference is required")
          @Size(max = 64, message = "subscription.reference must not exceed 64 characters")
          String reference,
      String description) {}
}
