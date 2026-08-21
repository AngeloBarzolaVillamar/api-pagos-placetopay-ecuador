package com.placetopay.payments.infrastructure.placetopay;

import com.placetopay.payments.domain.gateway.AutopayGateway;
import com.placetopay.payments.domain.model.AutopayRecurringConfig;
import com.placetopay.payments.domain.model.Money;
import com.placetopay.payments.infrastructure.placetopay.dto.AutopayRecurringRequestDto;
import com.placetopay.payments.infrastructure.placetopay.dto.AutopayRequestDto;
import com.placetopay.payments.infrastructure.placetopay.dto.AutopaySessionRequest;
import com.placetopay.payments.infrastructure.placetopay.dto.CancelAutopayResponse;
import com.placetopay.payments.infrastructure.placetopay.dto.CreateSessionResponse;
import com.placetopay.payments.infrastructure.placetopay.dto.PlacetoPayAmount;
import com.placetopay.payments.infrastructure.placetopay.dto.PlacetoPayStatus;
import org.springframework.stereotype.Component;

/**
 * Adapter implementing {@link AutopayGateway} using {@link PlacetoPayAutopayClient}.
 *
 * <p>Converts domain {@link CreateAutopaySessionRequest} to the PlacetoPay AutoPay API
 * DTO {@link AutopaySessionRequest}, calls the client, and converts the response back
 * to a domain-level {@link CreateAutopaySessionResult}.
 */
@Component
public class PlacetoPayAutopayGatewayAdapter implements AutopayGateway {

  private final PlacetoPayAutopayClient client;

  public PlacetoPayAutopayGatewayAdapter(PlacetoPayAutopayClient client) {
    this.client = client;
  }

  @Override
  public CreateAutopaySessionResult createAutopaySession(CreateAutopaySessionRequest request) {
    AutopayRecurringConfig rc = request.recurringConfig();

    AutopayRecurringRequestDto recurringDto =
        new AutopayRecurringRequestDto(
            rc.recurringType(),
            rc.periodicity(),
            rc.interval(),
            rc.maxPeriods(),
            rc.startDate(),
            rc.nextPayment(),
            rc.dueDate(),
            rc.notificationUrl());

    Money amount = request.amount();

    AutopayRequestDto autopayDto =
        new AutopayRequestDto(
            request.action(),
            request.reference(),
            request.description(),
            request.dueDay(),
            recurringDto,
            new PlacetoPayAmount(amount.currency(), amount.total()));

    AutopaySessionRequest apiRequest =
        new AutopaySessionRequest(
            null,
            "autopay",
            autopayDto,
            request.returnUrl(),
            request.cancelUrl(),
            request.ipAddress(),
            request.userAgent(),
            request.locale(),
            null,
            null);

    CreateSessionResponse response = client.createAutopaySession(apiRequest);

    PlacetoPayStatus status = response.status();

    return new CreateAutopaySessionResult(
        response.requestId(),
        response.processUrl(),
        status != null ? status.status() : null,
        status != null ? status.reason() : null,
        status != null ? status.message() : null);
  }

  @Override
  public CancelAutopayResult cancelAutopay(CancelAutopayRequest request) {
    CancelAutopayResponse response = client.cancelAutopay(request.autopayId(), request.locale());

    PlacetoPayStatus status = response.status();

    return new CancelAutopayResult(
        status != null ? status.status() : null,
        status != null ? status.reason() : null,
        status != null ? status.message() : null,
        status != null ? status.date() : null,
        response.id());
  }
}
