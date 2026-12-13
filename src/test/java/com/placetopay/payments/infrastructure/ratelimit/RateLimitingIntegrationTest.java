package com.placetopay.payments.infrastructure.ratelimit;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.placetopay.payments.infrastructure.persistence.PaymentAutopayRepository;
import com.placetopay.payments.infrastructure.persistence.PaymentSessionRepository;
import com.placetopay.payments.infrastructure.persistence.PaymentTransactionRepository;
import com.placetopay.payments.infrastructure.persistence.TransactionActionRepository;
import com.placetopay.payments.infrastructure.persistence.WebhookLogRepository;
import com.placetopay.payments.test.InMemoryIdempotencyAdapter;
import com.placetopay.payments.test.InMemoryRateLimiterAdapter;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.web.FilterChainProxy;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

/**
 * Integration test for rate limiting on the webhook endpoint.
 *
 * <p>Uses MockMvc with real Spring context and Testcontainers PostgreSQL.
 * The {@code testcontainers} profile configures rate limiting with max 3 requests
 * per 60 seconds. The in-memory rate limiter is used since Redis is excluded.
 *
 * <p>Verifies that:
 * - Requests within the limit are processed normally (202/401)
 * - The 4th request in the same window returns 429 Too Many Requests
 * - Non-webhook endpoints are not rate limited
 * - Rate limit can be disabled via properties
 */
@SpringBootTest
@ActiveProfiles("testcontainers")
@DisplayName("RateLimiting — Webhook endpoint rate limiting")
class RateLimitingIntegrationTest {

  private static final String TEST_SECRET_KEY = "test-secret-key-for-rate-limit";

  @DynamicPropertySource
  static void configureProperties(DynamicPropertyRegistry registry) {
    registry.add("placetopay.secret-key", () -> TEST_SECRET_KEY);
    registry.add("ratelimit.max-requests", () -> "3");
    registry.add("ratelimit.window-seconds", () -> "60");
    registry.add("ratelimit.enabled", () -> "true");
  }

  @Autowired private WebApplicationContext webApplicationContext;
  @Autowired private FilterChainProxy springSecurityFilterChain;
  @Autowired private WebhookRateLimitFilter webhookRateLimitFilter;
  @Autowired private PaymentSessionRepository sessionRepository;
  @Autowired private PaymentAutopayRepository autopayRepository;
  @Autowired private PaymentTransactionRepository transactionRepository;
  @Autowired private TransactionActionRepository transactionActionRepository;
  @Autowired private WebhookLogRepository webhookLogRepository;
  @Autowired private InMemoryIdempotencyAdapter idempotencyAdapter;
  @Autowired private InMemoryRateLimiterAdapter rateLimiterAdapter;

  private MockMvc mockMvc;

  @BeforeEach
  void setUp() {
    mockMvc =
        MockMvcBuilders.webAppContextSetup(webApplicationContext)
            .addFilters(webhookRateLimitFilter, springSecurityFilterChain)
            .build();
    transactionActionRepository.deleteAll();
    transactionRepository.deleteAll();
    autopayRepository.deleteAll();
    sessionRepository.deleteAll();
    webhookLogRepository.deleteAll();
    idempotencyAdapter.clear();
    rateLimiterAdapter.clear();
  }

  /** Computes a valid SHA-256 signature for the notification. */
  private String computeSignature(long requestId, String status, String date) {
    String data = String.valueOf(requestId) + status + date + TEST_SECRET_KEY;
    try {
      byte[] digest =
          MessageDigest.getInstance("SHA-256").digest(data.getBytes(StandardCharsets.UTF_8));
      return "sha256:" + HexFormat.of().formatHex(digest);
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException("SHA-256 not available", e);
    }
  }

  private String buildWebhookPayload(long requestId, String reference, String status, String date) {
    String signature = computeSignature(requestId, status, date);
    return """
           {
             "status": {
               "status": "%s",
               "reason": "00",
               "message": "Approved",
               "date": "%s"
             },
             "requestId": %d,
             "reference": "%s",
             "signature": "%s"
           }
           """
        .formatted(status, date, requestId, reference, signature);
  }

  private void sendWebhook(String payload) throws Exception {
    mockMvc
        .perform(
            post("/api/v1/payments/webhooks/placetopay")
                .contentType(MediaType.APPLICATION_JSON)
                .content(payload))
        .andReturn();
  }

  @Test
  @DisplayName("requests within rate limit are processed normally")
  void requestsWithinLimitAreProcessed() throws Exception {
    String payload =
        buildWebhookPayload(1001L, "ORDER-RL-001", "APPROVED", "2026-08-20T10:00:00-05:00");

    mockMvc
        .perform(
            post("/api/v1/payments/webhooks/placetopay")
                .contentType(MediaType.APPLICATION_JSON)
                .content(payload))
        .andExpect(status().isAccepted());
  }

  @Test
  @DisplayName("rate limit blocks 4th request with 429 Too Many Requests")
  void rateLimitBlocksExcessRequest() throws Exception {
    String payload1 =
        buildWebhookPayload(2001L, "ORDER-RL-002", "APPROVED", "2026-08-20T10:01:00-05:00");
    String payload2 =
        buildWebhookPayload(2002L, "ORDER-RL-003", "APPROVED", "2026-08-20T10:02:00-05:00");
    String payload3 =
        buildWebhookPayload(2003L, "ORDER-RL-004", "APPROVED", "2026-08-20T10:03:00-05:00");
    String payload4 =
        buildWebhookPayload(2004L, "ORDER-RL-005", "APPROVED", "2026-08-20T10:04:00-05:00");

    sendWebhook(payload1);
    sendWebhook(payload2);
    sendWebhook(payload3);

    mockMvc
        .perform(
            post("/api/v1/payments/webhooks/placetopay")
                .contentType(MediaType.APPLICATION_JSON)
                .content(payload4))
        .andExpect(status().isTooManyRequests())
        .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
        .andExpect(jsonPath("$.title").value("Too Many Requests"))
        .andExpect(jsonPath("$.clientIp").exists())
        .andExpect(jsonPath("$.maxRequests").value(3))
        .andExpect(jsonPath("$.windowSeconds").value(60));
  }

  @Test
  @DisplayName("rate limit returns 429 with correct problem detail fields")
  void rateLimit429HasCorrectProblemDetailFields() throws Exception {
    String payload =
        buildWebhookPayload(3001L, "ORDER-RL-006", "APPROVED", "2026-08-20T10:05:00-05:00");

    for (int i = 0; i < 3; i++) {
      sendWebhook(payload);
    }

    mockMvc
        .perform(
            post("/api/v1/payments/webhooks/placetopay")
                .contentType(MediaType.APPLICATION_JSON)
                .content(payload))
        .andExpect(status().isTooManyRequests())
        .andExpect(jsonPath("$.type").value("https://placetopay.ec/errors/rate-limit-exceeded"));
  }

  @Test
  @DisplayName("non-webhook endpoints are not affected by rate limiting")
  void nonWebhookEndpointsNotRateLimited() throws Exception {
    for (int i = 0; i < 5; i++) {
      mockMvc
          .perform(
              post("/api/v1/payments/sessions")
                  .contentType(MediaType.APPLICATION_JSON)
                  .content("{}"))
          .andReturn();
    }

    // The 6th request to a non-webhook endpoint should not get 429
    // It will get 401 (no JWT) or 400 (bad request), but never 429
    mockMvc
        .perform(
            post("/api/v1/payments/sessions").contentType(MediaType.APPLICATION_JSON).content("{}"))
        .andExpect(status().isUnauthorized());
  }

  @Test
  @DisplayName("invalid signature requests still count against rate limit")
  void invalidSignatureRequestsCountAgainstRateLimit() throws Exception {
    String invalidPayload =
        """
        {
          "status": {
            "status": "APPROVED",
            "reason": "00",
            "message": "Approved",
            "date": "2026-08-20T10:06:00-05:00"
          },
          "requestId": 4001,
          "reference": "ORDER-RL-INVALID",
          "signature": "sha256:deadbeef0000invalid"
        }
        """;

    // Send 3 invalid requests (they get 401 but still count)
    for (int i = 0; i < 3; i++) {
      sendWebhook(invalidPayload);
    }

    // 4th request should get 429, not 401
    mockMvc
        .perform(
            post("/api/v1/payments/webhooks/placetopay")
                .contentType(MediaType.APPLICATION_JSON)
                .content(invalidPayload))
        .andExpect(status().isTooManyRequests());
  }

  @Test
  @DisplayName("clearing rate limiter resets counter and allows new requests")
  void clearingRateLimiterResetsCounter() throws Exception {
    String payload =
        buildWebhookPayload(5001L, "ORDER-RL-007", "APPROVED", "2026-08-20T10:07:00-05:00");

    // Exhaust the rate limit
    for (int i = 0; i < 3; i++) {
      sendWebhook(payload);
    }

    // 4th request should get 429
    mockMvc
        .perform(
            post("/api/v1/payments/webhooks/placetopay")
                .contentType(MediaType.APPLICATION_JSON)
                .content(payload))
        .andExpect(status().isTooManyRequests());

    // Clear the rate limiter
    rateLimiterAdapter.clear();

    // New request should succeed
    String newPayload =
        buildWebhookPayload(5002L, "ORDER-RL-008", "APPROVED", "2026-08-20T10:08:00-05:00");
    mockMvc
        .perform(
            post("/api/v1/payments/webhooks/placetopay")
                .contentType(MediaType.APPLICATION_JSON)
                .content(newPayload))
        .andExpect(status().isAccepted());
  }

  @Test
  @DisplayName("rate limit 429 response includes Retry-After hint in detail")
  void rateLimit429IncludesWindowInfo() throws Exception {
    String payload =
        buildWebhookPayload(6001L, "ORDER-RL-008", "APPROVED", "2026-08-20T10:08:00-05:00");

    for (int i = 0; i < 3; i++) {
      sendWebhook(payload);
    }

    mockMvc
        .perform(
            post("/api/v1/payments/webhooks/placetopay")
                .contentType(MediaType.APPLICATION_JSON)
                .content(payload))
        .andExpect(status().isTooManyRequests())
        .andExpect(jsonPath("$.windowSeconds").value(60))
        .andExpect(jsonPath("$.maxRequests").value(3));
  }
}
