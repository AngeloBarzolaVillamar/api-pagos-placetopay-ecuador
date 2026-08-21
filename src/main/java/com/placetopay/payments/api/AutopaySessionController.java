package com.placetopay.payments.api;

import com.placetopay.payments.application.CreateAutopaySessionUseCase;
import com.placetopay.payments.application.command.CreateAutopaySessionCommand;
import com.placetopay.payments.application.dto.CreateAutopaySessionResult;
import com.placetopay.payments.api.dto.CreateAutopaySessionApiRequest;
import com.placetopay.payments.api.dto.CreateAutopaySessionApiRequest.RecurringRequest;
import com.placetopay.payments.api.dto.CreateSessionApiResponse;
import com.placetopay.payments.domain.model.AutopayRecurringConfig;
import com.placetopay.payments.domain.model.Money;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.headers.Header;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.Optional;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

/**
 * REST controller for PlacetoPay AutoPay session management.
 *
 * <p>Exposes endpoints for creating autopay sessions — sessions that allow payers
 * to authorize automated recurring charges on their payment method.
 */
@RestController
@RequestMapping("/api/v1/payments/autopays/sessions")
@Tag(name = "AutoPay Sessions", description = "Create and manage PlacetoPay AutoPay sessions")
public class AutopaySessionController {

  private final CreateAutopaySessionUseCase createUseCase;

  public AutopaySessionController(CreateAutopaySessionUseCase createUseCase) {
    this.createUseCase = createUseCase;
  }

  /**
   * Creates a PlacetoPay AutoPay session.
   *
   * <p>Creates a session that redirects the payer to the PlacetoPay AutoPay interface
   * where they can authorize automated recurring charges on their payment method.
   *
   * @param request the autopay session creation request
   * @return 201 Created with the session details and process URL
   */
  @PostMapping
  @ResponseStatus(HttpStatus.CREATED)
  @Operation(
      summary = "Create an autopay session",
      description =
          "Creates a PlacetoPay AutoPay session and returns the process URL for payer"
              + " authorization. The payer must be redirected to the processUrl to accept the"
              + " autopay terms and select their payment method.")
  @ApiResponses({
    @ApiResponse(
        responseCode = "201",
        description = "Autopay session created successfully",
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
      @Valid @RequestBody CreateAutopaySessionApiRequest request) {

    RecurringRequest recurring = request.recurring();

    AutopayRecurringConfig recurringConfig =
        new AutopayRecurringConfig(
            recurring.type(),
            recurring.periodicity(),
            recurring.interval(),
            recurring.maxPeriods(),
            recurring.startDate(),
            recurring.nextPayment(),
            recurring.dueDate(),
            recurring.notificationUrl());

    Integer dueDay = null;
    if (request.dueDay() != null && !request.dueDay().isBlank()) {
      dueDay = Integer.parseInt(request.dueDay());
    }

    CreateAutopaySessionCommand command =
        new CreateAutopaySessionCommand(
            request.reference(),
            request.description(),
            request.action(),
            dueDay,
            recurringConfig,
            new Money(request.currency(), request.amount()),
            request.returnUrl(),
            request.cancelUrl(),
            request.ipAddress(),
            request.userAgent(),
            request.locale());

    CreateAutopaySessionResult result = createUseCase.execute(command);

    URI location =
        ServletUriComponentsBuilder.fromCurrentRequest()
            .path("/{reference}")
            .buildAndExpand(result.reference())
            .toUri();

    CreateSessionApiResponse response =
        new CreateSessionApiResponse(
            result.id(),
            result.requestId(),
            result.reference(),
            result.status(),
            result.processUrl(),
            result.statusMessage());

    return ResponseEntity.created(location).body(response);
  }
}
