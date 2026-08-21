package com.placetopay.payments.api;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.placetopay.payments.infrastructure.persistence.PaymentAutopayRepository;
import com.placetopay.payments.infrastructure.persistence.PaymentSessionEntity;
import com.placetopay.payments.infrastructure.persistence.PaymentSessionRepository;
import com.placetopay.payments.infrastructure.persistence.PaymentTransactionRepository;
import com.placetopay.payments.infrastructure.persistence.TransactionActionRepository;
import com.placetopay.payments.infrastructure.persistence.WebhookLogRepository;
import com.placetopay.payments.test.InMemoryRateLimiterAdapter;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.OffsetDateTime;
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
 * Integration test for POST /api/v1/payments/webhooks/placetopay.
 *
 * <p>Uses MockMvc with real Spring context and Testcontainers PostgreSQL.
 * The webhook endpoint is publicly accessible (no JWT) — signature validation
 * ensures authenticity.
 */
@SpringBootTest
@ActiveProfiles("testcontainers")
@DisplayName("WebhookController — POST /api/v1/payments/webhooks/placetopay")
class WebhookControllerIntegrationTest {

  private static final String TEST_SECRET_KEY = "test-secret-key-for-integration";

  @DynamicPropertySource
  static void configureProperties(DynamicPropertyRegistry registry) {
    registry.add("placetopay.secret-key", () -> TEST_SECRET_KEY);
  }

  @Autowired private WebApplicationContext webApplicationContext;
  @Autowired private FilterChainProxy springSecurityFilterChain;
  @Autowired private PaymentSessionRepository sessionRepository;
  @Autowired private PaymentAutopayRepository autopayRepository;
  @Autowired private PaymentTransactionRepository transactionRepository;
  @Autowired private TransactionActionRepository transactionActionRepository;
  @Autowired private WebhookLogRepository webhookLogRepository;
  @Autowired private InMemoryRateLimiterAdapter rateLimiterAdapter;

  private MockMvc mockMvc;

  @BeforeEach
  void setUp() {
    mockMvc =
        MockMvcBuilders.webAppContextSetup(webApplicationContext)
            .addFilters(springSecurityFilterChain)
            .build();
    transactionActionRepository.deleteAll();
    transactionRepository.deleteAll();
    autopayRepository.deleteAll();
    sessionRepository.deleteAll();
    webhookLogRepository.deleteAll();
    rateLimiterAdapter.clear();
  }

  /** Inserts a PENDING session entity for webhook tests. */
  private void insertSession(String reference, Long requestId, String status) {
    OffsetDateTime now = OffsetDateTime.now();
    PaymentSessionEntity entity =
        PaymentSessionEntity.builder()
            .id(java.util.UUID.randomUUID())
            .requestId(requestId)
            .merchantReference(reference)
            .sessionType("PAYMENT")
            .status(status)
            .processUrl("https://checkout-test.placetopay.ec/session/" + requestId + "/abc")
            .description("Test session")
            .currency("USD")
            .amountTotal(new BigDecimal("100.00"))
            .allowPartial(false)
            .subscribe(false)
            .returnUrl("https://example.com/return")
            .ipAddress("127.0.0.1")
            .userAgent("TestAgent/1.0")
            .expirationAt(now.plusMinutes(15))
            .rawRequest("{}")
            .createdAt(now)
            .updatedAt(now)
            .build();
    sessionRepository.save(entity);
  }

  /**
   * Computes a valid SHA-256 signature for the notification.
   *
   * @param requestId the PlacetoPay session identifier
   * @param status the status.status field
   * @param date the status.date field
   * @return the signature with "sha256:" prefix
   */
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

  @Test
  @DisplayName("valid signature updates session status and returns 202")
  void webhookValidSignatureUpdatesSession() throws Exception {
    insertSession("ORDER-WH-001", 555L, "PENDING");

    String status = "APPROVED";
    String date = "2026-08-18T12:00:00-05:00";
    String signature = computeSignature(555L, status, date);

    String payload =
        """
        {
          "status": {
            "status": "%s",
            "reason": "00",
            "message": "Approved",
            "date": "%s"
          },
          "requestId": 555,
          "reference": "ORDER-WH-001",
          "signature": "%s"
        }
        """
            .formatted(status, date, signature);

    mockMvc
        .perform(
            post("/api/v1/payments/webhooks/placetopay")
                .contentType(MediaType.APPLICATION_JSON)
                .content(payload))
        .andExpect(status().isAccepted())
        .andExpect(jsonPath("$.requestId").value(555))
        .andExpect(jsonPath("$.reference").value("ORDER-WH-001"))
        .andExpect(jsonPath("$.status").value("APPROVED"))
        .andExpect(jsonPath("$.processed").value(true))
        .andExpect(jsonPath("$.sessionStatus").value("APPROVED"));

    var updated = sessionRepository.findByRequestId(555L);
    org.junit.jupiter.api.Assertions.assertTrue(updated.isPresent());
    org.junit.jupiter.api.Assertions.assertEquals("APPROVED", updated.get().getStatus());

    var logs = webhookLogRepository.findAll();
    org.junit.jupiter.api.Assertions.assertEquals(1, logs.size());
    org.junit.jupiter.api.Assertions.assertTrue(logs.get(0).isSignatureValid());
    org.junit.jupiter.api.Assertions.assertTrue(logs.get(0).isProcessed());
  }

  @Test
  @DisplayName("invalid signature returns 401 and logs the webhook")
  void webhookInvalidSignatureReturns401() throws Exception {
    insertSession("ORDER-WH-002", 666L, "PENDING");

    String payload =
        """
        {
          "status": {
            "status": "APPROVED",
            "reason": "00",
            "message": "Approved",
            "date": "2026-08-18T12:00:00-05:00"
          },
          "requestId": 666,
          "reference": "ORDER-WH-002",
          "signature": "sha256:deadbeef0000invalid"
        }
        """;

    mockMvc
        .perform(
            post("/api/v1/payments/webhooks/placetopay")
                .contentType(MediaType.APPLICATION_JSON)
                .content(payload))
        .andExpect(status().isUnauthorized())
        .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
        .andExpect(jsonPath("$.title").value("Unauthorized"));

    var unchanged = sessionRepository.findByRequestId(666L);
    org.junit.jupiter.api.Assertions.assertTrue(unchanged.isPresent());
    org.junit.jupiter.api.Assertions.assertEquals("PENDING", unchanged.get().getStatus());

    var logs = webhookLogRepository.findAll();
    org.junit.jupiter.api.Assertions.assertEquals(1, logs.size());
    org.junit.jupiter.api.Assertions.assertFalse(logs.get(0).isSignatureValid());
    org.junit.jupiter.api.Assertions.assertFalse(logs.get(0).isProcessed());
  }

  @Test
  @DisplayName("webhook works without JWT authentication (public endpoint)")
  void webhookNoAuthRequired() throws Exception {
    String status = "REJECTED";
    String date = "2026-08-18T13:00:00-05:00";
    String signature = computeSignature(777L, status, date);

    String payload =
        """
        {
          "status": {
            "status": "%s",
            "reason": "MC",
            "message": "Rejected by payer",
            "date": "%s"
          },
          "requestId": 777,
          "reference": "ORDER-WH-003",
          "signature": "%s"
        }
        """
            .formatted(status, date, signature);

    mockMvc
        .perform(
            post("/api/v1/payments/webhooks/placetopay")
                .contentType(MediaType.APPLICATION_JSON)
                .content(payload))
        .andExpect(status().isAccepted())
        .andExpect(jsonPath("$.processed").value(false));
  }

  @Test
  @DisplayName("webhook for unknown requestId returns 202 with processed=false")
  void webhookUnknownRequestIdReturns202() throws Exception {
    String status = "APPROVED";
    String date = "2026-08-18T14:00:00-05:00";
    String signature = computeSignature(999L, status, date);

    String payload =
        """
        {
          "status": {
            "status": "%s",
            "reason": "00",
            "message": "Approved",
            "date": "%s"
          },
          "requestId": 999,
          "reference": "UNKNOWN-REF",
          "signature": "%s"
        }
        """
            .formatted(status, date, signature);

    mockMvc
        .perform(
            post("/api/v1/payments/webhooks/placetopay")
                .contentType(MediaType.APPLICATION_JSON)
                .content(payload))
        .andExpect(status().isAccepted())
        .andExpect(jsonPath("$.requestId").value(999))
        .andExpect(jsonPath("$.processed").value(false));

    var logs = webhookLogRepository.findAll();
    org.junit.jupiter.api.Assertions.assertEquals(1, logs.size());
    org.junit.jupiter.api.Assertions.assertTrue(logs.get(0).isSignatureValid());
    org.junit.jupiter.api.Assertions.assertFalse(logs.get(0).isProcessed());
  }

  @Test
  @DisplayName("malformed JSON payload returns 400 Bad Request")
  void webhookMalformedJsonReturns400() throws Exception {
    mockMvc
        .perform(
            post("/api/v1/payments/webhooks/placetopay")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{invalid json"))
        .andExpect(status().isBadRequest())
        .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
        .andExpect(jsonPath("$.title").value("Bad Request"));
  }

  @Test
  @DisplayName("webhook with same status does not change session")
  void webhookSameStatusNoChange() throws Exception {
    insertSession("ORDER-WH-005", 111L, "APPROVED");

    String status = "APPROVED";
    String date = "2026-08-18T15:00:00-05:00";
    String signature = computeSignature(111L, status, date);

    String payload =
        """
        {
          "status": {
            "status": "%s",
            "reason": "00",
            "message": "Already approved",
            "date": "%s"
          },
          "requestId": 111,
          "reference": "ORDER-WH-005",
          "signature": "%s"
        }
        """
            .formatted(status, date, signature);

    mockMvc
        .perform(
            post("/api/v1/payments/webhooks/placetopay")
                .contentType(MediaType.APPLICATION_JSON)
                .content(payload))
        .andExpect(status().isAccepted())
        .andExpect(jsonPath("$.processed").value(true))
        .andExpect(jsonPath("$.sessionStatus").value("APPROVED"));
  }
}
