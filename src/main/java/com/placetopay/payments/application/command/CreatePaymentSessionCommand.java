package com.placetopay.payments.application.command;

import com.placetopay.payments.domain.model.Dispersion;
import com.placetopay.payments.domain.model.Recurring;
import com.placetopay.payments.domain.model.SessionType;
import com.placetopay.payments.domain.model.SubscriptionDetails;
import java.math.BigDecimal;
import java.util.List;

/**
 * Command for creating a new payment session.
 *
 * <p>Carries the input data from the API layer to the use case.
 * Validation is performed at the API boundary via Bean Validation.
 *
 * @param merchantReference unique business reference for the session
 * @param currency ISO 4217 currency code (e.g. "USD")
 * @param amount total amount to charge
 * @param description payment description shown to the payer
 * @param allowPartial whether partial payments are allowed
 * @param subscribe whether to tokenize the payment method for future charges
 * @param recurring recurring payment configuration (optional, null for one-time payments)
 * @param dispersion dispersion (split-payment) entries (optional, null/empty for no dispersion)
 * @param returnUrl URL to redirect the payer after completing checkout
 * @param cancelUrl URL to redirect the payer if they cancel (optional)
 * @param ipAddress IP address of the payer
 * @param userAgent user agent of the payer's browser
 * @param locale locale for the checkout page (e.g. "es_EC")
 * @param sessionType type of session (PAYMENT or CHECKIN for preauthorization)
 * @param subscription subscription details (optional, null for non-subscription sessions)
 */
public record CreatePaymentSessionCommand(
    String merchantReference,
    String currency,
    BigDecimal amount,
    String description,
    boolean allowPartial,
    boolean subscribe,
    Recurring recurring,
    List<Dispersion> dispersion,
    String returnUrl,
    String cancelUrl,
    String ipAddress,
    String userAgent,
    String locale,
    SessionType sessionType,
    SubscriptionDetails subscription) {}
