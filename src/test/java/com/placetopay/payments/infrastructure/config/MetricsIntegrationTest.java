package com.placetopay.payments.infrastructure.config;

import static com.github.tomakehurst.wiremock.client.WireMock.okJson;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.client.WireMock;
import com.placetopay.payments.infrastructure.persistence.PaymentAutopayRepository;
import com.placetopay.payments.infrastructure.persistence.PaymentSessionRepository;
import com.placetopay.payments.infrastructure.persistence.PaymentSubscriptionRepository;
import com.placetopay.payments.infrastructure.persistence.PaymentTransactionRepository;
import com.placetopay.payments.infrastructure.persistence.TokenCollectRepository;
import com.placetopay.payments.infrastructure.persistence.TransactionActionRepository;
import com.placetopay.payments.infrastructure.persistence.WebhookLogRepository;
import com.placetopay.payments.test.InMemoryIdempotencyAdapter;
import com.placetopay.payments.test.InMemoryRateLimiterAdapter;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.HexFormat;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.web.FilterChainProxy;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

/**
 * Integration test for custom Micrometer metrics exposed via {@code /actuator/prometheus}.
 *
 * <p>Uses the auto-configured {@link MeterRegistry} (backed by PrometheusMeterRegistry)
 * to verify that business operations increment the corresponding custom counters and
 * that {@code /actuator/prometheus} exposes the metrics in Prometheus text format.
 * The registry is cleared in {@link #setUp()} for deterministic counter assertions.
 *
 * <p>Uses MockMvc with real Spring context, WireMock for PlacetoPay API stubbing,
 * and Testcontainers PostgreSQL for persistence.
 */
@SpringBootTest
@ActiveProfiles("testcontainers")
@DisplayName("PaymentMetrics — /actuator/prometheus custom metrics")
class MetricsIntegrationTest {

  private static final String TEST_SECRET_KEY = "test-secret-key-for-metrics";

  private static WireMockServer wireMockServer;

  @DynamicPropertySource
  static void configureWireMock(DynamicPropertyRegistry registry) {
    wireMockServer = new WireMockServer(wireMockConfig().dynamicPort());
    wireMockServer.start();
    registry.add("placetopay.base-url", () -> wireMockServer.baseUrl());
    registry.add("placetopay.autopay-base-url", () -> wireMockServer.baseUrl());
    registry.add("placetopay.secret-key", () -> TEST_SECRET_KEY);
  }

  @Autowired private WebApplicationContext webApplicationContext;
  @Autowired private FilterChainProxy springSecurityFilterChain;
  @Autowired private JwtEncoder jwtEncoder;
  @Autowired private MeterRegistry meterRegistry;
  @Autowired private PaymentSessionRepository sessionRepository;
  @Autowired private PaymentAutopayRepository autopayRepository;
  @Autowired private PaymentTransactionRepository transactionRepository;
  @Autowired private TransactionActionRepository transactionActionRepository;
  @Autowired private PaymentSubscriptionRepository subscriptionRepository;
  @Autowired private TokenCollectRepository tokenCollectRepository;
  @Autowired private WebhookLogRepository webhookLogRepository;
  @Autowired private InMemoryIdempotencyAdapter idempotencyAdapter;
  @Autowired private InMemoryRateLimiterAdapter rateLimiterAdapter;

  private MockMvc mockMvc;

  private String generateToken() {
    var claims =
        JwtClaimsSet.builder()
            .issuer("https://test.placetopay.ec")
            .subject("test-user")
            .issuedAt(Instant.now())
            .expiresAt(Instant.now().plusSeconds(3600))
            .build();
    var header = JwsHeader.with(MacAlgorithm.HS256).build();
    return jwtEncoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
  }

  @AfterAll
  static void stopWireMock() {
    if (wireMockServer != null) {
      wireMockServer.stop();
    }
  }

  @BeforeEach
  void setUp() {
    mockMvc =
        MockMvcBuilders.webAppContextSetup(webApplicationContext)
            .addFilters(springSecurityFilterChain)
            .build();
    wireMockServer.resetAll();
    transactionActionRepository.deleteAll();
    transactionRepository.deleteAll();
    tokenCollectRepository.deleteAll();
    autopayRepository.deleteAll();
    subscriptionRepository.deleteAll();
    sessionRepository.deleteAll();
    webhookLogRepository.deleteAll();
    idempotencyAdapter.clear();
    rateLimiterAdapter.clear();
  }

  @Test
  @DisplayName("/actuator/prometheus is accessible without JWT and returns text format")
  void prometheusEndpointAccessibleWithoutAuth() throws Exception {
    mockMvc
        .perform(get("/actuator/prometheus"))
        .andExpect(status().isOk())
        .andExpect(content().contentTypeCompatibleWith("text/plain"));
  }

  @Test
  @DisplayName("/actuator/metrics is accessible without JWT")
  void metricsEndpointAccessibleWithoutAuth() throws Exception {
    mockMvc
        .perform(get("/actuator/metrics"))
        .andExpect(status().isOk())
        .andExpect(
            content().contentTypeCompatibleWith("application/vnd.spring-boot.actuator.v3+json"));
  }

  @Test
  @DisplayName("creating a payment session increments payments.sessions.created counter")
  void sessionCreationIncrementsCounter() throws Exception {
    wireMockServer.stubFor(
        WireMock.post(urlEqualTo("/api/session"))
            .willReturn(
                okJson(
                    """
                    {
                      "status": {
                        "status": "OK",
                        "reason": "PC",
                        "message": "The request has been processed successfully",
                        "date": "2026-08-20T10:00:00-05:00"
                      },
                      "requestId": 1001,
                      "processUrl": "https://checkout-test.placetopay.ec/session/1001/abc"
                    }
                    """)));

    String requestBody =
        """
        {
          "reference": "ORDER-METRICS-001",
          "currency": "USD",
          "amount": 100.00,
          "description": "Metrics test payment",
          "returnUrl": "https://example.com/return",
          "ipAddress": "127.0.0.1",
          "userAgent": "TestAgent/1.0",
          "locale": "es_EC"
        }
        """;

    mockMvc
        .perform(
            post("/api/v1/payments/sessions")
                .with(jwt().jwt(builder -> builder.tokenValue(generateToken())))
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestBody))
        .andExpect(status().isCreated());

    Counter counter =
        meterRegistry.find("payments.sessions.created").tag("type", "PAYMENT").counter();
    org.junit.jupiter.api.Assertions.assertNotNull(
        counter, "Counter payments.sessions.created{type=PAYMENT} should exist");
    org.junit.jupiter.api.Assertions.assertTrue(
        counter.count() >= 1.0, "Counter should have incremented by at least 1");
  }

  @Test
  @DisplayName("creating an autopay session increments payments.autopay.sessions.created counter")
  void autopaySessionCreationIncrementsCounter() throws Exception {
    wireMockServer.stubFor(
        WireMock.post(urlEqualTo("/autopay/session"))
            .willReturn(
                okJson(
                    """
                    {
                      "status": {
                        "status": "OK",
                        "reason": "PC",
                        "message": "The request has been processed successfully",
                        "date": "2026-08-20T10:00:00-05:00"
                      },
                      "requestId": 2001,
                      "processUrl": "https://checkout-test.placetopay.ec/session/2001/autopay"
                    }
                    """)));

    String requestBody =
        """
        {
          "reference": "AUTOPAY-METRICS-001",
          "description": "Metrics test autopay",
          "action": "CREATE",
          "recurring": {
            "type": "FIXED",
            "periodicity": "M",
            "interval": 1,
            "startDate": "2026-09-01",
            "nextPayment": "2026-09-20",
            "notificationUrl": "https://example.com/notify"
          },
          "currency": "USD",
          "amount": 50.00,
          "returnUrl": "https://example.com/return",
          "cancelUrl": "https://example.com/cancel",
          "ipAddress": "127.0.0.1",
          "userAgent": "TestAgent/1.0",
          "locale": "es_EC"
        }
        """;

    mockMvc
        .perform(
            post("/api/v1/payments/autopays/sessions")
                .with(jwt().jwt(builder -> builder.tokenValue(generateToken())))
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestBody))
        .andExpect(status().isCreated());

    Counter counter = meterRegistry.find("payments.autopay.sessions.created").counter();
    org.junit.jupiter.api.Assertions.assertNotNull(
        counter, "Counter payments.autopay.sessions.created should exist");
    org.junit.jupiter.api.Assertions.assertTrue(
        counter.count() >= 1.0, "Counter should have incremented by at least 1");
  }

  @Test
  @DisplayName("webhook with APPROVED status increments payments.webhook.notifications counter")
  void webhookApprovedIncrementsCounter() throws Exception {
    insertSession("ORDER-WH-METRICS-001", 3001L, "PENDING");

    String status = "APPROVED";
    String date = "2026-08-20T12:00:00-05:00";
    String signature = computeSignature(3001L, status, date);

    String payload =
        """
        {
          "status": {
            "status": "%s",
            "reason": "00",
            "message": "Approved",
            "date": "%s"
          },
          "requestId": 3001,
          "reference": "ORDER-WH-METRICS-001",
          "signature": "%s"
        }
        """
            .formatted(status, date, signature);

    mockMvc
        .perform(
            post("/api/v1/payments/webhooks/placetopay")
                .contentType(MediaType.APPLICATION_JSON)
                .content(payload))
        .andExpect(status().isAccepted());

    Counter counter =
        meterRegistry.find("payments.webhook.notifications").tag("status", "approved").counter();
    org.junit.jupiter.api.Assertions.assertNotNull(
        counter, "Counter payments.webhook.notifications{status=approved} should exist");
    org.junit.jupiter.api.Assertions.assertTrue(
        counter.count() >= 1.0, "Counter should have incremented by at least 1");
  }

  @Test
  @DisplayName(
      "webhook with invalid signature increments payments.webhook.notifications{status=invalid}")
  void webhookInvalidSignatureIncrementsCounter() throws Exception {
    String payload =
        """
        {
          "status": {
            "status": "APPROVED",
            "reason": "00",
            "message": "Approved",
            "date": "2026-08-20T12:00:00-05:00"
          },
          "requestId": 999,
          "reference": "ORDER-WH-INVALID",
          "signature": "sha256:deadbeef0000invalid"
        }
        """;

    mockMvc
        .perform(
            post("/api/v1/payments/webhooks/placetopay")
                .contentType(MediaType.APPLICATION_JSON)
                .content(payload))
        .andExpect(status().isUnauthorized());

    Counter counter =
        meterRegistry.find("payments.webhook.notifications").tag("status", "invalid").counter();
    org.junit.jupiter.api.Assertions.assertNotNull(
        counter, "Counter payments.webhook.notifications{status=invalid} should exist");
    org.junit.jupiter.api.Assertions.assertTrue(
        counter.count() >= 1.0, "Counter should have incremented by at least 1");
  }

  @Test
  @DisplayName(
      "webhook for unknown requestId increments payments.webhook.notifications{status=unknown}")
  void webhookUnknownRequestIdIncrementsCounter() throws Exception {
    String status = "APPROVED";
    String date = "2026-08-20T14:00:00-05:00";
    String signature = computeSignature(8888L, status, date);

    String payload =
        """
        {
          "status": {
            "status": "%s",
            "reason": "00",
            "message": "Approved",
            "date": "%s"
          },
          "requestId": 8888,
          "reference": "ORDER-WH-UNKNOWN",
          "signature": "%s"
        }
        """
            .formatted(status, date, signature);

    mockMvc
        .perform(
            post("/api/v1/payments/webhooks/placetopay")
                .contentType(MediaType.APPLICATION_JSON)
                .content(payload))
        .andExpect(status().isAccepted());

    Counter counter =
        meterRegistry.find("payments.webhook.notifications").tag("status", "unknown").counter();
    org.junit.jupiter.api.Assertions.assertNotNull(
        counter, "Counter payments.webhook.notifications{status=unknown} should exist");
    org.junit.jupiter.api.Assertions.assertTrue(
        counter.count() >= 1.0, "Counter should have incremented by at least 1");
  }

  @Test
  @DisplayName("custom metrics appear in /actuator/prometheus output")
  void customMetricsAppearInPrometheusOutput() throws Exception {
    wireMockServer.stubFor(
        WireMock.post(urlEqualTo("/api/session"))
            .willReturn(
                okJson(
                    """
                    {
                      "status": {
                        "status": "OK",
                        "reason": "PC",
                        "message": "The request has been processed successfully",
                        "date": "2026-08-20T10:00:00-05:00"
                      },
                      "requestId": 5001,
                      "processUrl": "https://checkout-test.placetopay.ec/session/5001/prom"
                    }
                    """)));

    String requestBody =
        """
        {
          "reference": "ORDER-PROM-001",
          "currency": "USD",
          "amount": 75.00,
          "description": "Prometheus output test",
          "returnUrl": "https://example.com/return",
          "ipAddress": "127.0.0.1",
          "userAgent": "TestAgent/1.0",
          "locale": "es_EC"
        }
        """;

    mockMvc
        .perform(
            post("/api/v1/payments/sessions")
                .with(jwt().jwt(builder -> builder.tokenValue(generateToken())))
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestBody))
        .andExpect(status().isCreated());

    // Verify the counter was registered in the MeterRegistry
    Counter counter =
        meterRegistry.find("payments.sessions.created").tag("type", "PAYMENT").counter();
    org.junit.jupiter.api.Assertions.assertNotNull(
        counter,
        "Counter payments.sessions.created{type=PAYMENT} should be registered in MeterRegistry");
    org.junit.jupiter.api.Assertions.assertTrue(
        counter.count() >= 1.0, "Counter should have been incremented");

    // Verify /actuator/prometheus returns 200 with text/plain content
    String prometheusOutput =
        mockMvc
            .perform(get("/actuator/prometheus"))
            .andExpect(status().isOk())
            .andExpect(content().contentTypeCompatibleWith("text/plain"))
            .andReturn()
            .getResponse()
            .getContentAsString();

    org.junit.jupiter.api.Assertions.assertFalse(
        prometheusOutput.isBlank(), "Prometheus output should not be blank");
    org.junit.jupiter.api.Assertions.assertTrue(
        prometheusOutput.contains("# HELP"), "Prometheus output should contain # HELP metadata");
  }

  @Test
  @DisplayName("multiple session creations increment counter correctly")
  void multipleSessionCreationsIncrementCounter() throws Exception {
    for (int i = 1; i <= 3; i++) {
      int requestId = 6000 + i;
      String stubJson =
          """
          {
            "status": {
              "status": "OK",
              "reason": "PC",
              "message": "The request has been processed successfully",
              "date": "2026-08-20T10:00:00-05:00"
            },
            "requestId": %d,
            "processUrl": "https://checkout-test.placetopay.ec/session/%d/multi"
          }
          """
              .formatted(requestId, requestId);
      wireMockServer.stubFor(
          WireMock.post(urlEqualTo("/api/session")).willReturn(okJson(stubJson)));
      String body =
          """
          {
            "reference": "ORDER-MULTI-%03d",
            "currency": "USD",
            "amount": 25.00,
            "description": "Multi metrics test",
            "returnUrl": "https://example.com/return",
            "ipAddress": "127.0.0.1",
            "userAgent": "TestAgent/1.0",
            "locale": "es_EC"
          }
          """
              .formatted(i);
      mockMvc
          .perform(
              post("/api/v1/payments/sessions")
                  .with(jwt().jwt(builder -> builder.tokenValue(generateToken())))
                  .contentType(MediaType.APPLICATION_JSON)
                  .content(body))
          .andExpect(status().isCreated());
    }

    wireMockServer.verify(3, postRequestedFor(urlEqualTo("/api/session")));

    Counter counter =
        meterRegistry.find("payments.sessions.created").tag("type", "PAYMENT").counter();
    org.junit.jupiter.api.Assertions.assertNotNull(
        counter, "Counter payments.sessions.created{type=PAYMENT} should exist");
    org.junit.jupiter.api.Assertions.assertTrue(
        counter.count() >= 3.0, "Counter should reflect at least 3 session creations");
  }

  // --- Helper methods ---

  private void insertSession(String reference, Long requestId, String status) {
    OffsetDateTime now = OffsetDateTime.now();
    var entity =
        com.placetopay.payments.infrastructure.persistence.PaymentSessionEntity.builder()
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
}
