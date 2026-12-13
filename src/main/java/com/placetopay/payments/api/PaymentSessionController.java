package com.placetopay.payments.api;

import com.placetopay.payments.api.dto.CreateSessionApiRequest;
import com.placetopay.payments.api.dto.CreateSessionApiRequest.DispersionRequest;
import com.placetopay.payments.api.dto.CreateSessionApiRequest.RecurringRequest;
import com.placetopay.payments.api.dto.CreateSessionApiRequest.SubscriptionRequest;
import com.placetopay.payments.api.dto.CreateSessionApiResponse;
import com.placetopay.payments.api.dto.GetSessionApiResponse;
import com.placetopay.payments.application.CancelSessionUseCase;
import com.placetopay.payments.application.CreatePaymentSessionUseCase;
import com.placetopay.payments.application.GetPaymentSessionUseCase;
import com.placetopay.payments.application.command.CreatePaymentSessionCommand;
import com.placetopay.payments.application.dto.CancelPaymentSessionResult;
import com.placetopay.payments.application.dto.CreatePaymentSessionResult;
import com.placetopay.payments.application.dto.GetPaymentSessionResult;
import com.placetopay.payments.domain.model.Dispersion;
import com.placetopay.payments.domain.model.Money;
import com.placetopay.payments.domain.model.Recurring;
import com.placetopay.payments.domain.model.SessionType;
import com.placetopay.payments.domain.model.SubscriptionDetails;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.headers.Header;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.net.URI;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

/**
 * REST controller for payment session endpoints.
 */
@RestController
@RequestMapping("/api/v1/payments/sessions")
@Tag(name = "Payment Sessions", description = "Create and manage PlacetoPay checkout sessions")
public class PaymentSessionController {

  private final CreatePaymentSessionUseCase createUseCase;
  private final GetPaymentSessionUseCase getUseCase;
  private final CancelSessionUseCase cancelUseCase;

  public PaymentSessionController(
      CreatePaymentSessionUseCase createUseCase,
      GetPaymentSessionUseCase getUseCase,
      CancelSessionUseCase cancelUseCase) {
    this.createUseCase = createUseCase;
    this.getUseCase = getUseCase;
    this.cancelUseCase = cancelUseCase;
  }

  /**
   * Creates a new payment session.
   *
   * <p>Creates a PlacetoPay checkout session, persists it, and returns the process URL
   * for redirecting the payer.
   *
   * @param request the session creation request
   * @return 201 Created with the session details
   */
  @PostMapping
  @ResponseStatus(HttpStatus.CREATED)
  @Operation(
      summary = "Create a payment session",
      description = "Creates a PlacetoPay checkout session and returns the process URL")
  @ApiResponses({
    @ApiResponse(
        responseCode = "201",
        description = "Session created successfully",
        content = @Content(schema = @Schema(implementation = CreateSessionApiResponse.class)),
        headers = @Header(name = "Location", description = "URI of the created session")),
    @ApiResponse(
        responseCode = "400",
        description = "Validation error",
        content =
            @Content(
                schema = @Schema(implementation = org.springframework.http.ProblemDetail.class))),
    @ApiResponse(
        responseCode = "409",
        description = "Duplicate session — a session with the same reference already exists",
        content =
            @Content(
                schema = @Schema(implementation = org.springframework.http.ProblemDetail.class))),
    @ApiResponse(
        responseCode = "502",
        description = "Gateway error — PlacetoPay rejected the request",
        content =
            @Content(
                schema = @Schema(implementation = org.springframework.http.ProblemDetail.class)))
  })
  public ResponseEntity<CreateSessionApiResponse> create(
      @Valid @RequestBody CreateSessionApiRequest request) {

    CreatePaymentSessionCommand command =
        new CreatePaymentSessionCommand(
            request.reference(),
            request.currency(),
            request.amount(),
            request.description(),
            request.allowPartial() != null && request.allowPartial(),
            request.subscribe() != null && request.subscribe(),
            toDomainRecurring(request.recurring()),
            toDomainDispersion(request.dispersion()),
            request.returnUrl(),
            request.cancelUrl(),
            request.ipAddress(),
            request.userAgent(),
            request.locale(),
            SessionType.fromApiValue(request.type()),
            toDomainSubscription(request.subscription()));

    CreatePaymentSessionResult result = createUseCase.execute(command);

    URI location =
        ServletUriComponentsBuilder.fromCurrentRequest()
            .path("/{reference}")
            .buildAndExpand(result.merchantReference())
            .toUri();

    CreateSessionApiResponse response =
        new CreateSessionApiResponse(
            result.id(),
            result.requestId(),
            result.merchantReference(),
            result.status(),
            result.processUrl(),
            result.statusMessage());

    return ResponseEntity.created(location).body(response);
  }

  /**
   * Retrieves a payment session by its merchant reference.
   *
   * <p>If the session is still PENDING, the status is refreshed from PlacetoPay
   * before returning. Terminal statuses are returned from the local database.
   *
   * @param reference the merchant business reference
   * @return 200 OK with the session details
   */
  @GetMapping("/{reference}")
  @Operation(
      summary = "Get a payment session",
      description =
          "Retrieves a payment session by merchant reference. "
              + "PENDING sessions are refreshed from PlacetoPay.")
  @ApiResponses({
    @ApiResponse(
        responseCode = "200",
        description = "Session found",
        content = @Content(schema = @Schema(implementation = GetSessionApiResponse.class))),
    @ApiResponse(
        responseCode = "404",
        description = "Session not found",
        content =
            @Content(
                schema = @Schema(implementation = org.springframework.http.ProblemDetail.class))),
    @ApiResponse(
        responseCode = "502",
        description = "Gateway error — PlacetoPay query failed",
        content =
            @Content(
                schema = @Schema(implementation = org.springframework.http.ProblemDetail.class)))
  })
  public ResponseEntity<GetSessionApiResponse> get(@PathVariable String reference) {
    GetPaymentSessionResult result = getUseCase.execute(reference);

    GetSessionApiResponse response =
        new GetSessionApiResponse(
            result.id(),
            result.requestId(),
            result.merchantReference(),
            result.status(),
            result.statusReason(),
            result.statusMessage(),
            result.processUrl(),
            result.currency(),
            result.amount(),
            result.createdAt(),
            result.updatedAt(),
            result.subscriptions().stream()
                .map(
                    s ->
                        new GetSessionApiResponse.SubscriptionSummary(
                            s.id(),
                            s.status(),
                            s.type(),
                            s.token(),
                            s.subtoken(),
                            s.franchise(),
                            s.franchiseName(),
                            s.lastDigits(),
                            s.validUntil()))
                .toList());

    return ResponseEntity.ok(response);
  }

  /**
   * Cancels a pending payment session.
   *
   * <p>Only sessions in PENDING status can be cancelled. The cancellation is
   * forwarded to PlacetoPay, and the local database is updated with the new status.
   *
   * @param reference the merchant business reference
   * @return 200 OK with the updated session details
   */
  @PostMapping("/{reference}/cancel")
  @Operation(
      summary = "Cancel a payment session",
      description =
          "Cancels a pending PlacetoPay checkout session. "
              + "Only PENDING sessions can be cancelled.")
  @ApiResponses({
    @ApiResponse(
        responseCode = "200",
        description = "Session cancelled successfully",
        content = @Content(schema = @Schema(implementation = GetSessionApiResponse.class))),
    @ApiResponse(
        responseCode = "404",
        description = "Session not found",
        content =
            @Content(
                schema = @Schema(implementation = org.springframework.http.ProblemDetail.class))),
    @ApiResponse(
        responseCode = "409",
        description = "Session is not in PENDING status — cannot be cancelled",
        content =
            @Content(
                schema = @Schema(implementation = org.springframework.http.ProblemDetail.class))),
    @ApiResponse(
        responseCode = "502",
        description = "Gateway error — PlacetoPay rejected the cancellation",
        content =
            @Content(
                schema = @Schema(implementation = org.springframework.http.ProblemDetail.class))),
    @ApiResponse(
        responseCode = "503",
        description = "Payment gateway temporarily unavailable",
        content =
            @Content(
                schema = @Schema(implementation = org.springframework.http.ProblemDetail.class)))
  })
  public ResponseEntity<GetSessionApiResponse> cancel(@PathVariable String reference) {
    CancelPaymentSessionResult result = cancelUseCase.execute(reference);

    GetSessionApiResponse response =
        new GetSessionApiResponse(
            result.id(),
            result.requestId(),
            result.merchantReference(),
            result.status(),
            result.statusReason(),
            result.statusMessage(),
            result.processUrl(),
            result.currency(),
            result.amount(),
            result.createdAt(),
            result.updatedAt(),
            java.util.List.of());

    return ResponseEntity.ok(response);
  }

  private Recurring toDomainRecurring(RecurringRequest recurring) {
    if (recurring == null) {
      return null;
    }
    return new Recurring(
        recurring.periodicity(), recurring.interval(), recurring.maxPeriods(), recurring.dueDate());
  }

  private java.util.List<Dispersion> toDomainDispersion(
      java.util.List<DispersionRequest> dispersion) {
    if (dispersion == null || dispersion.isEmpty()) {
      return java.util.List.of();
    }
    return dispersion.stream()
        .map(
            d ->
                new Dispersion(
                    d.agreement(),
                    d.agreementType(),
                    new Money(d.amount().currency(), d.amount().total())))
        .toList();
  }

  private SubscriptionDetails toDomainSubscription(SubscriptionRequest subscription) {
    if (subscription == null) {
      return null;
    }
    return new SubscriptionDetails(subscription.reference(), subscription.description());
  }
}
