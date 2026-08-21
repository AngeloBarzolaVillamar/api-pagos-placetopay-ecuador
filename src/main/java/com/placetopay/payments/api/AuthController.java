package com.placetopay.payments.api;

import com.placetopay.payments.api.dto.LoginApiRequest;
import com.placetopay.payments.api.dto.LoginApiResponse;
import com.placetopay.payments.application.AuthenticateUseCase;
import com.placetopay.payments.application.InvalidCredentialsException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST controller for authentication endpoints.
 *
 * <p>Provides JWT token issuance for authenticated access to the Payments API.
 * The login endpoint is public (no JWT required to access it).
 */
@RestController
@RequestMapping("/api/v1/auth")
@Tag(name = "Authentication", description = "JWT token issuance for API authentication")
public class AuthController {

  private final AuthenticateUseCase authenticateUseCase;

  public AuthController(AuthenticateUseCase authenticateUseCase) {
    this.authenticateUseCase = authenticateUseCase;
  }

  /**
   * Authenticates a user and returns a JWT token.
   *
   * @param request the login credentials
   * @return 200 OK with the JWT token
   */
  @PostMapping("/login")
  @Operation(
      summary = "Login and obtain JWT token",
      description = "Validates credentials and returns a Bearer JWT token for API authentication")
  @ApiResponses({
    @ApiResponse(
        responseCode = "200",
        description = "Authentication successful",
        content = @Content(schema = @Schema(implementation = LoginApiResponse.class))),
    @ApiResponse(
        responseCode = "400",
        description = "Validation error — missing or blank fields",
        content =
            @Content(
                schema = @Schema(implementation = org.springframework.http.ProblemDetail.class))),
    @ApiResponse(
        responseCode = "401",
        description = "Invalid credentials",
        content =
            @Content(
                schema = @Schema(implementation = org.springframework.http.ProblemDetail.class))),
    @ApiResponse(
        responseCode = "500",
        description = "Auth credentials not configured on the server",
        content =
            @Content(
                schema = @Schema(implementation = org.springframework.http.ProblemDetail.class)))
  })
  public ResponseEntity<LoginApiResponse> login(@Valid @RequestBody LoginApiRequest request) {
    String token = authenticateUseCase.execute(request.username(), request.password());
    LoginApiResponse response =
        new LoginApiResponse(token, "Bearer", authenticateUseCase.expirationSeconds());
    return ResponseEntity.ok(response);
  }
}
