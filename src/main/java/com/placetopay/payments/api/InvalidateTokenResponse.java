package com.placetopay.payments.api;

import com.placetopay.payments.application.dto.InvalidateTokenResult;
import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * Response body for POST /api/v1/payments/tokens/{token}/invalidate.
 *
 * @param subscriptionId the subscription whose token was invalidated
 * @param token          the token that was invalidated (masked)
 * @param status         invalidation status (APPROVED, FAILED)
 * @param statusReason   reason code from the gateway
 * @param statusMessage  human-readable status message
 * @param statusDate     date-time when the subscription was updated locally
 * @param updatedAt      date-time when the subscription was updated locally
 */
public record InvalidateTokenResponse(
    UUID subscriptionId,
    String token,
    String status,
    String statusReason,
    String statusMessage,
    String statusDate,
    OffsetDateTime updatedAt) {

  /**
   * Converts an application-layer result to an API response.
   *
   * <p>The token is masked to show only the first 6 and last 4 characters,
   * preventing full token exposure in the API response.
   *
   * @param result the application result
   * @return the API response
   */
  public static InvalidateTokenResponse from(InvalidateTokenResult result) {
    return new InvalidateTokenResponse(
        result.subscriptionId(),
        maskToken(result.token()),
        result.status(),
        result.statusReason(),
        result.statusMessage(),
        result.statusDate(),
        result.updatedAt());
  }

  /**
   * Masks a token showing only the first 6 and last 4 characters.
   *
   * @param token the full token string
   * @return masked token (e.g. "e07ca9...0c49"), or the original if too short
   */
  static String maskToken(String token) {
    if (token == null || token.length() <= 10) {
      return token;
    }
    return token.substring(0, 6) + "..." + token.substring(token.length() - 4);
  }
}
