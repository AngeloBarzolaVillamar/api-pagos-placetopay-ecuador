package com.placetopay.payments.api;

import com.placetopay.payments.api.dto.WebhookNotificationResponse;
import com.placetopay.payments.application.HandleNotificationUseCase;
import com.placetopay.payments.application.dto.HandleNotificationResult;
import com.placetopay.payments.infrastructure.placetopay.dto.NotificationRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.json.JsonMapper;

/**
 * REST controller for PlacetoPay webhook notifications.
 *
 * <p>This endpoint is publicly accessible (no JWT authentication) because PlacetoPay
 * sends server-to-server notifications. Signature validation ensures authenticity.
 */
@RestController
@RequestMapping("/api/v1/payments/webhooks")
@Tag(name = "Webhooks", description = "PlacetoPay notification webhook endpoint")
public class WebhookController {

  private final HandleNotificationUseCase handleNotificationUseCase;
  private final JsonMapper jsonMapper;

  public WebhookController(
      HandleNotificationUseCase handleNotificationUseCase, JsonMapper jsonMapper) {
    this.handleNotificationUseCase = handleNotificationUseCase;
    this.jsonMapper = jsonMapper;
  }

  /**
   * Receives and processes a PlacetoPay webhook notification.
   *
   * <p>Validates the notification signature, updates the session status if valid,
   * and logs the webhook for audit purposes. Responds with 202 Accepted.
   *
   * @param rawPayload the raw JSON body from PlacetoPay
   * @return 202 Accepted with processing details
   */
  @PostMapping("/placetopay")
  @ResponseStatus(HttpStatus.ACCEPTED)
  @Operation(
      summary = "Handle PlacetoPay webhook notification",
      description =
          "Receives a PlacetoPay notification, validates the signature, updates the session "
              + "status, and logs the webhook. This endpoint is publicly accessible — "
              + "authentication is via signature validation, not JWT.")
  @ApiResponses({
    @ApiResponse(
        responseCode = "202",
        description = "Notification received and processed",
        content = @Content(schema = @Schema(implementation = WebhookNotificationResponse.class))),
    @ApiResponse(
        responseCode = "401",
        description = "Invalid signature — notification cannot be trusted",
        content =
            @Content(
                schema = @Schema(implementation = org.springframework.http.ProblemDetail.class)))
  })
  public ResponseEntity<WebhookNotificationResponse> handleNotification(
      @RequestBody String rawPayload) {

    NotificationRequest notification =
        jsonMapper.readValue(rawPayload, NotificationRequest.class);

    HandleNotificationResult result =
        handleNotificationUseCase.execute(notification, rawPayload);

    WebhookNotificationResponse response =
        new WebhookNotificationResponse(
            result.requestId(),
            result.reference(),
            result.status(),
            result.processed(),
            result.sessionStatus());

    return ResponseEntity.accepted().body(response);
  }
}
