package com.placetopay.payments.infrastructure.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Lightweight PlacetoPay connectivity check endpoint.
 *
 * <p>Provides a simple UP/DOWN status for the PlacetoPay API without depending on
 * Spring Boot's HealthIndicator (which was removed in Spring Boot 4). Accessible
 * at {@code /api/v1/health/placetopay} and protected by JWT in production.
 */
@RestController
@ConditionalOnProperty(
    name = "placetopay.health-check.enabled",
    havingValue = "true",
    matchIfMissing = true)
public class PlacetoPayHealthCheckController {

  private final String placetopayBaseUrl;

  public PlacetoPayHealthCheckController(
      @Value("${placetopay.base-url:https://checkout-test.placetopay.ec}") String baseUrl) {
    this.placetopayBaseUrl = baseUrl;
  }

  /**
   * Checks PlacetoPay API connectivity via a HEAD request.
   *
   * @return 200 with status UP if reachable, 503 with status DOWN if not
   */
  @GetMapping("/api/v1/health/placetopay")
  public org.springframework.http.ResponseEntity<java.util.Map<String, String>> checkPlacetoPay() {
    try {
      java.net.HttpURLConnection conn =
          (java.net.HttpURLConnection)
              java.net.URI.create(placetopayBaseUrl).toURL().openConnection();
      conn.setRequestMethod("HEAD");
      conn.setConnectTimeout(5000);
      conn.setReadTimeout(5000);
      conn.connect();
      int code = conn.getResponseCode();
      conn.disconnect();
      return org.springframework.http.ResponseEntity.ok(
          java.util.Map.of(
              "status", "UP",
              "baseUrl", placetopayBaseUrl,
              "httpStatus", String.valueOf(code)));
    } catch (Exception e) {
      return org.springframework.http.ResponseEntity.status(503)
          .body(
              java.util.Map.of(
                  "status", "DOWN",
                  "baseUrl", placetopayBaseUrl,
                  "error", e.getMessage()));
    }
  }
}
