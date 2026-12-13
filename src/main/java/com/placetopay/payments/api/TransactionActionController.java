package com.placetopay.payments.api;

import com.placetopay.payments.application.TransactionActionUseCase;
import com.placetopay.payments.application.dto.TransactionActionResult;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import java.math.BigDecimal;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST controller for transaction action endpoints.
 *
 * <p>Exposes POST /api/v1/payments/transactions/{internalReference}/{action} for performing
 * transaction actions: reverse, checkout, reauthorization, confirm, cancel.
 *
 * @see <a href="https://docs.placetopay.dev/en/checkout/api/reference/payment">PlacetoPay
 *     Transaction Actions</a>
 */
@RestController
@RequestMapping("/api/v1/payments/transactions")
@Tag(name = "Transaction Actions", description = "Operations on payment transactions")
public class TransactionActionController {

  private final TransactionActionUseCase transactionActionUseCase;

  public TransactionActionController(TransactionActionUseCase transactionActionUseCase) {
    this.transactionActionUseCase = transactionActionUseCase;
  }

  /**
   * Performs a transaction action.
   *
   * @param internalReference PlacetoPay internal transaction reference
   * @param action the action to perform (reverse, checkout, reauthorization, confirm, cancel)
   * @param request optional request body with amount details (required for checkout and
   *     reauthorization)
   * @return the result of the transaction action
   */
  @Operation(
      summary = "Perform a transaction action",
      description =
          "Performs a transaction action (reverse, checkout, reauthorization, confirm, cancel) "
              + "on an existing payment transaction via the PlacetoPay API.")
  @ApiResponses(
      value = {
        @ApiResponse(
            responseCode = "200",
            description = "Action completed successfully",
            content =
                @Content(
                    mediaType = MediaType.APPLICATION_JSON_VALUE,
                    schema = @Schema(implementation = TransactionActionResponse.class))),
        @ApiResponse(
            responseCode = "400",
            description = "Invalid request (missing amount for checkout/reauthorization)",
            content = @Content(mediaType = "application/problem+json")),
        @ApiResponse(
            responseCode = "404",
            description = "Transaction not found",
            content = @Content(mediaType = "application/problem+json")),
        @ApiResponse(
            responseCode = "502",
            description = "Gateway rejected the action",
            content = @Content(mediaType = "application/problem+json")),
        @ApiResponse(
            responseCode = "503",
            description = "Circuit breaker open",
            content = @Content(mediaType = "application/problem+json"))
      })
  @PostMapping("/{internalReference}/{action}")
  public ResponseEntity<TransactionActionResponse> performAction(
      @Parameter(description = "PlacetoPay internal transaction reference", required = true)
          @PathVariable
          @NotNull
          Long internalReference,
      @Parameter(
              description =
                  "Action to perform: reverse, checkout, reauthorization, confirm, cancel",
              required = true)
          @PathVariable
          @NotBlank
          @Pattern(
              regexp = "reverse|checkout|reauthorization|confirm|cancel",
              message =
                  "Action must be one of: reverse, checkout, reauthorization, confirm, cancel")
          String action,
      @Valid @RequestBody(required = false) TransactionActionApiRequest request) {

    String amountCurrency = null;
    BigDecimal amountTotal = null;

    if (request != null) {
      amountCurrency = request.amountCurrency();
      amountTotal = request.amountTotal();
    }

    TransactionActionResult result =
        transactionActionUseCase.execute(internalReference, action, amountCurrency, amountTotal);

    return ResponseEntity.ok(TransactionActionResponse.from(result));
  }
}
