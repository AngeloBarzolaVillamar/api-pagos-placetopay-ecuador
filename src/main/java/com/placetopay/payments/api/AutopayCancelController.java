package com.placetopay.payments.api;

import com.placetopay.payments.api.dto.CancelAutopayApiResponse;
import com.placetopay.payments.application.CancelAutopayUseCase;
import com.placetopay.payments.application.dto.CancelAutopayResult;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST controller for cancelling autopays.
 *
 * <p>Exposes {@code POST /api/v1/payments/autopays/{reference}/cancel} to cancel
 * an autopay via the PlacetoPay AutoPay API. Once cancelled, the autopay cannot
 * be reactivated.
 */
@RestController
@RequestMapping("/api/v1/payments/autopays")
@Tag(name = "AutoPay Cancellation", description = "Cancel a PlacetoPay AutoPay")
public class AutopayCancelController {

  private final CancelAutopayUseCase cancelUseCase;

  public AutopayCancelController(CancelAutopayUseCase cancelUseCase) {
    this.cancelUseCase = cancelUseCase;
  }

  /**
   * Cancels an autopay by its merchant reference.
   *
   * @param reference the merchant reference of the autopay to cancel
   * @return 200 OK with the cancelled autopay details
   */
  @PostMapping("/{reference}/cancel")
  @Operation(
      summary = "Cancel an autopay",
      description =
          "Cancels an autopay via the PlacetoPay AutoPay API. Once cancelled, the"
              + " autopay cannot be reactivated — a new one must be created.")
  @ApiResponses({
    @ApiResponse(
        responseCode = "200",
        description = "Autopay cancelled successfully",
        content = @Content(schema = @Schema(implementation = CancelAutopayApiResponse.class))),
    @ApiResponse(
        responseCode = "404",
        description = "Autopay not found",
        content =
            @Content(
                schema = @Schema(implementation = org.springframework.http.ProblemDetail.class))),
    @ApiResponse(
        responseCode = "409",
        description = "Autopay is not in a cancellable status",
        content =
            @Content(
                schema = @Schema(implementation = org.springframework.http.ProblemDetail.class))),
    @ApiResponse(
        responseCode = "502",
        description = "Gateway error — PlacetoPay rejected the cancellation",
        content =
            @Content(
                schema = @Schema(implementation = org.springframework.http.ProblemDetail.class)))
  })
  public ResponseEntity<CancelAutopayApiResponse> cancel(
      @Parameter(description = "Merchant reference of the autopay to cancel", required = true)
          @PathVariable
          String reference) {

    CancelAutopayResult result = cancelUseCase.execute(reference);

    CancelAutopayApiResponse response =
        new CancelAutopayApiResponse(
            result.id(),
            result.autopayId(),
            result.reference(),
            result.status(),
            result.statusReason(),
            result.statusMessage(),
            result.statusDate(),
            result.cancelReason(),
            result.cancelMessage());

    return ResponseEntity.ok(response);
  }
}
