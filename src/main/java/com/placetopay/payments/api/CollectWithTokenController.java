package com.placetopay.payments.api;

import com.placetopay.payments.application.CollectWithTokenUseCase;
import com.placetopay.payments.application.command.CollectWithTokenCommand;
import com.placetopay.payments.application.dto.CollectWithTokenResult;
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
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

/**
 * REST controller for token-based collection (charge without user interaction).
 */
@RestController
@RequestMapping("/api/v1/payments/collect")
@Tag(
    name = "Token Collection",
    description = "Charge a tokenized payment method without user interaction")
public class CollectWithTokenController {

  private final CollectWithTokenUseCase collectUseCase;

  public CollectWithTokenController(CollectWithTokenUseCase collectUseCase) {
    this.collectUseCase = collectUseCase;
  }

  /**
   * Charges a tokenized payment method.
   *
   * <p>Performs a server-to-server charge using a previously tokenized payment method
   * (subscription token). The subscription must exist and have an active token.
   *
   * @param request the collect request with token, payment details, and payer info
   * @return 201 Created with the collect result
   */
  @PostMapping
  @ResponseStatus(HttpStatus.CREATED)
  @Operation(
      summary = "Collect a charge using a token",
      description =
          "Charges a tokenized payment method (subscription token) without user interaction. "
              + "The subscription must exist with an active token.")
  @ApiResponses({
    @ApiResponse(
        responseCode = "201",
        description = "Collect processed successfully",
        content = @Content(schema = @Schema(implementation = CollectWithTokenResponse.class)),
        headers = @Header(name = "Location", description = "URI of the created collect record")),
    @ApiResponse(
        responseCode = "400",
        description = "Validation error — missing or invalid fields",
        content =
            @Content(
                schema = @Schema(implementation = org.springframework.http.ProblemDetail.class))),
    @ApiResponse(
        responseCode = "404",
        description = "Subscription not found for the given token",
        content =
            @Content(
                schema = @Schema(implementation = org.springframework.http.ProblemDetail.class))),
    @ApiResponse(
        responseCode = "502",
        description = "Gateway error — PlacetoPay rejected the collect request",
        content =
            @Content(
                schema = @Schema(implementation = org.springframework.http.ProblemDetail.class))),
    @ApiResponse(
        responseCode = "503",
        description = "Payment gateway temporarily unavailable (circuit breaker open)",
        content =
            @Content(
                schema = @Schema(implementation = org.springframework.http.ProblemDetail.class)))
  })
  public ResponseEntity<CollectWithTokenResponse> collect(
      @Valid @RequestBody CollectWithTokenApiRequest request) {

    CollectWithTokenCommand command =
        new CollectWithTokenCommand(
            request.token(),
            request.reference(),
            request.description(),
            request.currency(),
            request.amount(),
            request.payerName(),
            request.payerSurname(),
            request.payerEmail(),
            request.payerMobile(),
            request.payerDocument(),
            request.payerDocumentType(),
            request.expiration(),
            request.returnUrl(),
            request.ipAddress(),
            request.userAgent(),
            request.locale());

    CollectWithTokenResult result = collectUseCase.execute(command);

    URI location =
        ServletUriComponentsBuilder.fromCurrentRequest()
            .path("/{id}")
            .buildAndExpand(result.id())
            .toUri();

    return ResponseEntity.created(location).body(CollectWithTokenResponse.from(result));
  }
}
