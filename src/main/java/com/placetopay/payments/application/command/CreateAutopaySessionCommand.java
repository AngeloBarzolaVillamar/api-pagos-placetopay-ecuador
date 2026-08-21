package com.placetopay.payments.application.command;

import com.placetopay.payments.domain.model.AutopayRecurringConfig;
import com.placetopay.payments.domain.model.Money;
import java.util.Objects;

/**
 * Command for creating an autopay session via the PlacetoPay AutoPay API.
 *
 * <p>Carries all data needed by {@link com.placetopay.payments.application.CreateAutopaySessionUseCase}
 * to create a PaymentSession with type AUTOPAY, call the autopay gateway, and persist
 * both the session and a preliminary Autopay record.
 *
 * @param reference       merchant reference for the autopay
 * @param description     description shown to the payer
 * @param action          action type: "CREATE" or "EDIT"
 * @param dueDay          day of the month for charges (optional)
 * @param recurringConfig recurring payment configuration
 * @param amount          monetary amount (currency + total)
 * @param returnUrl       URL to redirect the payer after authorization
 * @param cancelUrl       URL to redirect the payer on cancel (optional)
 * @param ipAddress       IP address of the payer
 * @param userAgent       user agent of the payer's browser
 * @param locale          locale for the checkout page (e.g. "es_EC")
 */
public record CreateAutopaySessionCommand(
    String reference,
    String description,
    String action,
    Integer dueDay,
    AutopayRecurringConfig recurringConfig,
    Money amount,
    String returnUrl,
    String cancelUrl,
    String ipAddress,
    String userAgent,
    String locale) {

  public CreateAutopaySessionCommand {
    Objects.requireNonNull(reference, "reference must not be null");
    Objects.requireNonNull(action, "action must not be null");
    Objects.requireNonNull(recurringConfig, "recurringConfig must not be null");
    Objects.requireNonNull(amount, "amount must not be null");
    Objects.requireNonNull(returnUrl, "returnUrl must not be null");
    Objects.requireNonNull(ipAddress, "ipAddress must not be null");
    Objects.requireNonNull(userAgent, "userAgent must not be null");
  }
}
