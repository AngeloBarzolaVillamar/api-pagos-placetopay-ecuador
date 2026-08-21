package com.placetopay.payments.infrastructure.placetopay;

import com.placetopay.payments.domain.gateway.CheckoutGateway;
import com.placetopay.payments.domain.model.Dispersion;
import com.placetopay.payments.domain.model.PaymentSession;
import com.placetopay.payments.domain.model.Recurring;
import com.placetopay.payments.domain.model.SubscriptionDetails;
import com.placetopay.payments.infrastructure.placetopay.dto.CancelSessionResponse;
import com.placetopay.payments.infrastructure.placetopay.dto.CollectRequest;
import com.placetopay.payments.infrastructure.placetopay.dto.CollectResponse;
import com.placetopay.payments.infrastructure.placetopay.dto.InstrumentInvalidateRequest;
import com.placetopay.payments.infrastructure.placetopay.dto.InvalidateResponse;
import com.placetopay.payments.infrastructure.placetopay.dto.CreateSessionRequest;
import com.placetopay.payments.infrastructure.placetopay.dto.CreateSessionResponse;
import com.placetopay.payments.infrastructure.placetopay.dto.DispersionRequest;
import com.placetopay.payments.infrastructure.placetopay.dto.InstrumentTokenRequest;
import com.placetopay.payments.infrastructure.placetopay.dto.NameValuePairDto;
import com.placetopay.payments.infrastructure.placetopay.dto.PayerDto;
import com.placetopay.payments.infrastructure.placetopay.dto.PaymentInformation;
import com.placetopay.payments.infrastructure.placetopay.dto.PaymentRequest;
import com.placetopay.payments.infrastructure.placetopay.dto.PlacetoPayAmount;
import com.placetopay.payments.infrastructure.placetopay.dto.PlacetoPayStatus;
import com.placetopay.payments.infrastructure.placetopay.dto.QuerySessionResponse;
import com.placetopay.payments.infrastructure.placetopay.dto.RecurringRequest;
import com.placetopay.payments.infrastructure.placetopay.dto.SubscriptionRequestDto;
import com.placetopay.payments.infrastructure.placetopay.dto.SubscriptionResponseDto;
import java.time.format.DateTimeFormatter;
import java.util.List;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/**
 * Adapter implementing {@link CheckoutGateway} using {@link PlacetoPayClient}.
 *
 * <p>Converts domain {@link PaymentSession} to the PlacetoPay DTO
 * {@link CreateSessionRequest}, calls the client, and converts the response back
 * to a domain-level {@link CheckoutGateway.CreateSessionResult}.
 */
@Component
public class PlacetoPayGatewayAdapter implements CheckoutGateway {

  private static final DateTimeFormatter ISO_OFFSET_DATE_TIME =
      DateTimeFormatter.ISO_OFFSET_DATE_TIME;

  private final PlacetoPayClient client;
  private final JsonMapper jsonMapper;

  public PlacetoPayGatewayAdapter(PlacetoPayClient client, JsonMapper jsonMapper) {
    this.client = client;
    this.jsonMapper = jsonMapper;
  }

  @Override
  public CreateSessionResult createSession(PaymentSession session) {
    CreateSessionRequest request =
        new CreateSessionRequest(
            null,
            new PaymentRequest(
                session.merchantReference(),
                session.description(),
                new PlacetoPayAmount(session.amount().currency(), session.amount().total()),
                session.allowPartial(),
                session.subscribe(),
                toApiRecurring(session.recurring()),
                toApiDispersion(session.dispersion())),
            session.expirationAt().format(ISO_OFFSET_DATE_TIME),
            session.returnUrl(),
            session.cancelUrl(),
            session.ipAddress(),
            session.userAgent(),
            session.locale(),
            session.skipResult(),
            session.noBuyerFill(),
            session.sessionType().apiValue(),
            toApiSubscription(session.subscription()));

    CreateSessionResponse response = client.createSession(request);

    String rawRequest = serializeToJson(request);
    String rawResponse = serializeToJson(response);

    return new CreateSessionResult(
        response.requestId(),
        response.processUrl(),
        response.status() != null ? response.status().status() : null,
        response.status() != null ? response.status().reason() : null,
        response.status() != null ? response.status().message() : null,
        rawRequest,
        rawResponse);
  }

  @Override
  public QuerySessionResult querySessionStatus(long requestId) {
    QuerySessionResponse response = client.querySession(requestId);

    PlacetoPayStatus status = response.status();
    String paymentMethod = extractPaymentMethod(response.payment());

    return new QuerySessionResult(
        status != null ? status.status() : null,
        status != null ? status.reason() : null,
        status != null ? status.message() : null,
        status != null ? status.date() : null,
        paymentMethod,
        toSubscriptionQueryResult(response.subscription()));
  }

  @Override
  public CancelSessionResult cancelSession(long requestId) {
    CancelSessionResponse response = client.cancelSession(requestId);

    PlacetoPayStatus operationStatus = response.status();
    PlacetoPayStatus sessionStatus =
        response.session() != null ? response.session().status() : null;

    return new CancelSessionResult(
        operationStatus != null ? operationStatus.status() : null,
        operationStatus != null ? operationStatus.reason() : null,
        operationStatus != null ? operationStatus.message() : null,
        sessionStatus != null ? sessionStatus.status() : null,
        sessionStatus != null ? sessionStatus.date() : null,
        sessionStatus != null ? sessionStatus.reason() : null,
        sessionStatus != null ? sessionStatus.message() : null);
  }

  @Override
  public TransactionActionResult performTransactionAction(
      CheckoutGateway.TransactionActionRequest request) {
    PlacetoPayAmount amount =
        request.amountCurrency() != null
            ? new PlacetoPayAmount(request.amountCurrency(), request.amountTotal())
            : null;

    com.placetopay.payments.infrastructure.placetopay.dto.TransactionActionRequest apiRequest =
        new com.placetopay.payments.infrastructure.placetopay.dto.TransactionActionRequest(
            null, request.internalReference(), request.action(), amount);

    String rawRequest = serializeToJson(apiRequest);

    PaymentInformation response = client.performTransactionAction(apiRequest);

    String rawResponse = serializeToJson(response);

    PlacetoPayStatus status = response.status();
    String amountCurrency =
        response.amount() != null && response.amount().to() != null
            ? response.amount().to().currency()
            : null;
    java.math.BigDecimal amountTotal =
        response.amount() != null && response.amount().to() != null
            ? response.amount().to().total()
            : null;

    return new TransactionActionResult(
        status != null ? status.status() : null,
        status != null ? status.reason() : null,
        status != null ? status.message() : null,
        status != null ? status.date() : null,
        response.internalReference(),
        response.authorization(),
        amountCurrency,
        amountTotal,
        rawRequest,
        rawResponse);
  }

  @Override
  public CollectWithTokenResult collectWithToken(
      CheckoutGateway.CollectWithTokenRequest request) {
    PayerDto payer =
        new PayerDto(
            request.payerDocument(),
            request.payerDocumentType(),
            request.payerName(),
            request.payerSurname(),
            request.payerEmail(),
            request.payerMobile());

    PaymentRequest payment =
        new PaymentRequest(
            request.reference(),
            request.description(),
            new PlacetoPayAmount(request.currency(), request.amountTotal()),
            false,
            false,
            null,
            null);

    InstrumentTokenRequest instrument =
        new InstrumentTokenRequest(new InstrumentTokenRequest.TokenHolder(request.token()));

    CollectRequest apiRequest =
        new CollectRequest(
            null,
            request.locale(),
            payer,
            payment,
            instrument,
            request.expiration(),
            request.returnUrl(),
            request.ipAddress(),
            request.userAgent());

    String rawRequest = serializeToJson(apiRequest);

    CollectResponse response = client.collectWithToken(apiRequest);

    String rawResponse = serializeToJson(response);

    PlacetoPayStatus status = response.status();

    PaymentInformation firstPayment =
        response.payment() != null && !response.payment().isEmpty()
            ? response.payment().get(0)
            : null;

    return new CollectWithTokenResult(
        response.requestId(),
        status != null ? status.status() : null,
        status != null ? status.reason() : null,
        status != null ? status.message() : null,
        status != null ? status.date() : null,
        firstPayment != null ? firstPayment.internalReference() : null,
        firstPayment != null ? firstPayment.authorization() : null,
        firstPayment != null ? firstPayment.receipt() : null,
        firstPayment != null ? firstPayment.franchise() : null,
        firstPayment != null ? firstPayment.paymentMethod() : null,
        rawRequest,
        rawResponse);
  }

  @Override
  public InvalidateTokenResult invalidateToken(
      CheckoutGateway.InvalidateTokenRequest request) {
    InstrumentTokenRequest instrument =
        new InstrumentTokenRequest(new InstrumentTokenRequest.TokenHolder(request.token()));

    InstrumentInvalidateRequest apiRequest =
        new InstrumentInvalidateRequest(null, request.locale(), instrument);

    String rawRequest = serializeToJson(apiRequest);

    InvalidateResponse response = client.invalidateToken(apiRequest);

    String rawResponse = serializeToJson(response);

    PlacetoPayStatus status = response.status();

    return new InvalidateTokenResult(
        status != null ? status.status() : null,
        status != null ? status.reason() : null,
        status != null ? status.message() : null,
        status != null ? status.date() : null,
        rawRequest,
        rawResponse);
  }

  /**
   * Serializes an object to JSON string for audit logging.
   *
   * @param object the object to serialize
   * @return JSON string representation, or "{}" if serialization fails
   */
  private String serializeToJson(Object object) {
    if (object == null) {
      return "{}";
    }
    try {
      return jsonMapper.writeValueAsString(object);
    } catch (Exception e) {
      return "{}";
    }
  }

  /**
   * Extracts the payment method from the first payment entry with a non-null paymentMethod.
   *
   * @param payments list of payment information entries from the query response
   * @return the payment method string, or null if not available
   */
  private String extractPaymentMethod(List<PaymentInformation> payments) {
    if (payments == null || payments.isEmpty()) {
      return null;
    }
    return payments.stream()
        .map(PaymentInformation::paymentMethod)
        .filter(pm -> pm != null && !pm.isBlank())
        .findFirst()
        .orElse(null);
  }

  private SubscriptionRequestDto toApiSubscription(SubscriptionDetails subscription) {
    if (subscription == null) {
      return null;
    }
    return new SubscriptionRequestDto(subscription.reference(), subscription.description());
  }

  /**
   * Maps a PlacetoPay subscription response to a domain subscription query result.
   *
   * <p>Extracts token, subtoken, franchise, and other fields from the instrument
   * name-value pairs array returned by PlacetoPay.
   *
   * @param subscription the subscription response DTO, or null if no subscription
   * @return the domain subscription query result, or null if no subscription
   */
  private SubscriptionQueryResult toSubscriptionQueryResult(SubscriptionResponseDto subscription) {
    if (subscription == null) {
      return null;
    }

    String token = extractInstrumentValue(subscription.instrument(), "token");
    String subtoken = extractInstrumentValue(subscription.instrument(), "subtoken");
    String franchise = extractInstrumentValue(subscription.instrument(), "franchise");
    String franchiseName = extractInstrumentValue(subscription.instrument(), "franchiseName");
    String issuerName = extractInstrumentValue(subscription.instrument(), "issuerName");
    String lastDigits = extractInstrumentValue(subscription.instrument(), "lastDigits");
    String validUntil = extractInstrumentValue(subscription.instrument(), "validUntil");
    String installments = extractInstrumentValue(subscription.instrument(), "installments");

    String instrumentData = serializeToJson(subscription.instrument());

    return new SubscriptionQueryResult(
        subscription.status() != null ? subscription.status().status() : null,
        subscription.type(),
        token,
        subtoken,
        franchise,
        franchiseName,
        issuerName,
        lastDigits,
        validUntil,
        installments,
        instrumentData);
  }

  /**
   * Extracts a value from a PlacetoPay instrument name-value pair array by keyword.
   *
   * @param instrument the list of name-value pairs
   * @param keyword the keyword to search for (e.g. "token", "subtoken")
   * @return the value, or null if not found
   */
  private String extractInstrumentValue(List<NameValuePairDto> instrument, String keyword) {
    if (instrument == null || instrument.isEmpty()) {
      return null;
    }
    return instrument.stream()
        .filter(pair -> keyword.equals(pair.keyword()))
        .map(NameValuePairDto::value)
        .findFirst()
        .orElse(null);
  }

  private RecurringRequest toApiRecurring(Recurring recurring) {
    if (recurring == null) {
      return null;
    }
    return new RecurringRequest(
        recurring.periodicity(),
        recurring.interval(),
        recurring.maxPeriods(),
        recurring.dueDate());
  }

  private List<DispersionRequest> toApiDispersion(List<Dispersion> dispersion) {
    if (dispersion == null || dispersion.isEmpty()) {
      return null;
    }
    return dispersion.stream()
        .map(
            d ->
                new DispersionRequest(
                    d.agreement(),
                    d.agreementType(),
                    new PlacetoPayAmount(d.amount().currency(), d.amount().total())))
        .toList();
  }
}
