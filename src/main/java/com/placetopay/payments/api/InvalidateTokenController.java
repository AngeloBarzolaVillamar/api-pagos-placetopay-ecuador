package com.placetopay.payments.api;

import com.placetopay.payments.application.InvalidateTokenUseCase;
import com.placetopay.payments.application.dto.InvalidateTokenResult;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST controller for invalidating subscription tokens.
 */
@RestController
@RequestMapping("/api/v1/payments/tokens")
@Tag(name = "Token Management", description = "Invalidate tokenized payment methods")
public class InvalidateTokenController {

  private final InvalidateTokenUseCase invalidateUseCase;

  public InvalidateTokenController(InvalidateTokenUseCase invalidateUseCase) {
    this.invalidateUseCase = invalidateUseCase;
  }

  /**
   * Invalidates a subscription token so it can no longer be used for charges.
   *
   * <p>Calls the PlacetoPay API to invalidate the token, then updates the subscription
   * status to INVALIDATED. After this, the token or subtoken will no longer be usable.
   *
   * @param token the subscription token to invalidate (path variable)
   * @return 200 OK with the invalidation result
   */
  @PostMapping("/{token}/invalidate")
  @ResponseStatus(HttpStatus.OK)
  @Operation(
      summary = "Invalidate a subscription token",
      description =
          "Invalidates an existing subscription token so it can no longer be used for charges. "
              + "The subscription must exist with an active token.")
  @ApiResponses({
    @ApiResponse(
        responseCode = "200",
        description = "Token invalidated successfully",
        content = @Content(schema = @Schema(implementation = InvalidateTokenResponse.class))),
    @ApiResponse(
        responseCode = "404",
        description = "Subscription not found for the given token",
        content =
            @Content(
                schema = @Schema(implementation = org.springframework.http.ProblemDetail.class))),
    @ApiResponse(
        responseCode = "502",
        description = "Gateway error — PlacetoPay rejected the invalidation request",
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
  public ResponseEntity<InvalidateTokenResponse> invalidateToken(
      @Parameter(description = "The subscription token to invalidate", required = true)
          @PathVariable
          @NotBlank
          String token) {

    InvalidateTokenResult result = invalidateUseCase.execute(token, "es_EC");

    return ResponseEntity.ok(InvalidateTokenResponse.from(result));
  }
}
