package com.placetopay.payments.e2e;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.placetopay.payments.infrastructure.persistence.PaymentAutopayRepository;
import com.placetopay.payments.infrastructure.persistence.PaymentSessionRepository;
import com.placetopay.payments.infrastructure.persistence.PaymentSubscriptionRepository;
import com.placetopay.payments.infrastructure.persistence.PaymentTransactionRepository;
import com.placetopay.payments.infrastructure.persistence.TransactionActionRepository;
import com.placetopay.payments.infrastructure.persistence.WebhookLogRepository;
import com.placetopay.payments.test.InMemoryIdempotencyAdapter;
import com.placetopay.payments.test.InMemoryRateLimiterAdapter;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HexFormat;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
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
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

/**
 * End-to-end integration test against the real PlacetoPay sandbox API.
 *
 * <p>This test exercises the full REST API stack — controller → use case → gateway → PlacetoPay
 * sandbox → persistence — using real credentials. It is only executed when the environment
 * variables {@code PLACETOPAY_LOGIN} and {@code PLACETOPAY_SECRET_KEY} are set.
 *
 * <p>Flow: create session → query (PENDING) → cancel → query (REJECTED) → webhook → reverse
 * error case.
 *
 * <p>Run with:
 * <pre>
 * $env:PLACETOPAY_LOGIN="..."; $env:PLACETOPAY_SECRET_KEY="..."; $env:PLACETOPAY_BASE_URL="https://checkout-test.placetopay.ec"
 * mvn test -Dtest=E2ESandboxIntegrationTest -Dsurefire.useFile=false
 * </pre>
 */
@SpringBootTest
@ActiveProfiles("testcontainers")
@DisplayName("E2E Sandbox — Full flow against real PlacetoPay sandbox API")
@EnabledIfEnvironmentVariable(
    named = "PLACETOPAY_LOGIN",
    matches = ".+",
    disabledReason = "PLACETOPAY_LOGIN not set — skipping E2E sandbox test")
@EnabledIfEnvironmentVariable(
    named = "PLACETOPAY_SECRET_KEY",
    matches = ".+",
    disabledReason = "PLACETOPAY_SECRET_KEY not set — skipping E2E sandbox test")
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class E2ESandboxIntegrationTest {

  private static String login;
  private static String secretKey;
  private static String baseUrl;

  private static String createdReference;
  static long createdRequestId;

  @DynamicPropertySource
  static void configureSandbox(DynamicPropertyRegistry registry) {
    login = System.getenv("PLACETOPAY_LOGIN");
    secretKey = System.getenv("PLACETOPAY_SECRET_KEY");
    baseUrl =
        System.getenv().getOrDefault("PLACETOPAY_BASE_URL", "https://checkout-test.placetopay.ec");

    registry.add("placetopay.login", () -> login);
    registry.add("placetopay.secret-key", () -> secretKey);
    registry.add("placetopay.base-url", () -> baseUrl);
  }

  @Autowired private WebApplicationContext webApplicationContext;
  @Autowired private FilterChainProxy springSecurityFilterChain;
  @Autowired private JwtEncoder jwtEncoder;
  @Autowired private PaymentSessionRepository sessionRepository;
  @Autowired private PaymentAutopayRepository autopayRepository;
  @Autowired private PaymentTransactionRepository transactionRepository;
  @Autowired private TransactionActionRepository transactionActionRepository;
  @Autowired private PaymentSubscriptionRepository subscriptionRepository;
  @Autowired private WebhookLogRepository webhookLogRepository;
  @Autowired private InMemoryIdempotencyAdapter idempotencyAdapter;
  @Autowired private InMemoryRateLimiterAdapter rateLimiterAdapter;

  private MockMvc mockMvc;

  @BeforeAll
  static void verifyCredentials() {
    assumeTrue(login != null && !login.isBlank(), "PLACETOPAY_LOGIN must be set");
    assumeTrue(secretKey != null && !secretKey.isBlank(), "PLACETOPAY_SECRET_KEY must be set");
  }

  @BeforeEach
  void setUp() {
    mockMvc =
        MockMvcBuilders.webAppContextSetup(webApplicationContext)
            .addFilters(springSecurityFilterChain)
            .build();
    idempotencyAdapter.clear();
    rateLimiterAdapter.clear();
  }

  private String generateToken() {
    var claims =
        JwtClaimsSet.builder()
            .issuer("https://test.placetopay.ec")
            .subject("e2e-user")
            .issuedAt(Instant.now())
            .expiresAt(Instant.now().plusSeconds(3600))
            .build();
    var header = JwsHeader.with(MacAlgorithm.HS256).build();
    return jwtEncoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
  }

  private String computeSignature(long requestId, String status, String date) {
    String data = String.valueOf(requestId) + status + date + secretKey;
    try {
      byte[] digest =
          MessageDigest.getInstance("SHA-256").digest(data.getBytes(StandardCharsets.UTF_8));
      return "sha256:" + HexFormat.of().formatHex(digest);
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException("SHA-256 not available", e);
    }
  }

  @Test
  @Order(1)
  @DisplayName("1. Create payment session against real sandbox")
  void createSessionAgainstSandbox() throws Exception {
    createdReference = "E2E-" + System.currentTimeMillis();

    String requestBody =
        """
        {
          "reference": "%s",
          "currency": "USD",
          "amount": 1.00,
          "description": "E2E sandbox test payment",
          "returnUrl": "https://example.com/return",
          "cancelUrl": "https://example.com/cancel",
          "ipAddress": "127.0.0.1",
          "userAgent": "JUnit-E2E/1.0",
          "locale": "es_EC"
        }
        """
            .formatted(createdReference);

    MvcResult result =
        mockMvc
            .perform(
                post("/api/v1/payments/sessions")
                    .with(jwt().jwt(builder -> builder.tokenValue(generateToken())))
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(requestBody))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.id").exists())
            .andExpect(jsonPath("$.requestId").isNumber())
            .andExpect(jsonPath("$.reference").value(createdReference))
            .andExpect(jsonPath("$.status").value("PENDING"))
            .andExpect(jsonPath("$.processUrl").isString())
            .andExpect(header().exists("Location"))
            .andReturn();

    String responseBody = result.getResponse().getContentAsString();
    createdRequestId =
        Long.parseLong(
            responseBody.replaceAll(".*\"requestId\"\\s*:\\s*(\\d+).*", "$1"));

    assertTrue(createdRequestId > 0, "requestId should be positive from sandbox");

    var saved = sessionRepository.findByMerchantReference(createdReference);
    assertTrue(saved.isPresent(), "Session should be persisted in DB");
    assertEquals(createdRequestId, saved.get().getRequestId());

    System.out.println(
        "[E2E] Created session: reference="
            + createdReference
            + ", requestId="
            + createdRequestId);
  }

  @Test
  @Order(2)
  @DisplayName("2. Query session — should be PENDING (refreshed from sandbox)")
  void querySessionPending() throws Exception {
    assumeTrue(createdReference != null && createdRequestId > 0, "Step 1 must have run first");

    mockMvc
        .perform(
            get("/api/v1/payments/sessions/" + createdReference)
                .with(jwt().jwt(builder -> builder.tokenValue(generateToken())))
                .contentType(MediaType.APPLICATION_JSON))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.reference").value(createdReference))
        .andExpect(jsonPath("$.requestId").value(createdRequestId))
        .andExpect(jsonPath("$.status").value("PENDING"))
        .andExpect(jsonPath("$.processUrl").isString());

    System.out.println("[E2E] Queried session " + createdRequestId + " — status=PENDING");
  }

  @Test
  @Order(3)
  @DisplayName("3. Cancel session against real sandbox — should return REJECTED")
  void cancelSessionAgainstSandbox() throws Exception {
    assumeTrue(createdReference != null && createdRequestId > 0, "Step 1 must have run first");

    mockMvc
        .perform(
            post("/api/v1/payments/sessions/" + createdReference + "/cancel")
                .with(jwt().jwt(builder -> builder.tokenValue(generateToken())))
                .contentType(MediaType.APPLICATION_JSON))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.reference").value(createdReference))
        .andExpect(jsonPath("$.requestId").value(createdRequestId))
        .andExpect(jsonPath("$.status").value("REJECTED"));

    var saved = sessionRepository.findByMerchantReference(createdReference);
    assertTrue(saved.isPresent());
    assertEquals("REJECTED", saved.get().getStatus());

    System.out.println("[E2E] Cancelled session " + createdRequestId + " — status=REJECTED");
  }

  @Test
  @Order(4)
  @DisplayName("4. Query cancelled session — should be REJECTED (terminal, no gateway call)")
  void queryCancelledSession() throws Exception {
    assumeTrue(createdReference != null && createdRequestId > 0, "Step 1 must have run first");

    mockMvc
        .perform(
            get("/api/v1/payments/sessions/" + createdReference)
                .with(jwt().jwt(builder -> builder.tokenValue(generateToken())))
                .contentType(MediaType.APPLICATION_JSON))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.reference").value(createdReference))
        .andExpect(jsonPath("$.status").value("REJECTED"));

    System.out.println("[E2E] Queried cancelled session — status=REJECTED");
  }

  @Test
  @Order(5)
  @DisplayName("5. Webhook notification with valid signature — should return 202")
  void webhookNotificationWithValidSignature() throws Exception {
    assumeTrue(createdReference != null && createdRequestId > 0, "Step 1 must have run first");

    String status = "REJECTED";
    String date = OffsetDateTime.now().format(DateTimeFormatter.ISO_OFFSET_DATE_TIME);
    String signature = computeSignature(createdRequestId, status, date);

    String payload =
        """
        {
          "status": {
            "status": "%s",
            "reason": "CE",
            "message": "Session cancelled by merchant",
            "date": "%s"
          },
          "requestId": %d,
          "reference": "%s",
          "signature": "%s"
        }
        """
            .formatted(status, date, createdRequestId, createdReference, signature);

    mockMvc
        .perform(
            post("/api/v1/payments/webhooks/placetopay")
                .contentType(MediaType.APPLICATION_JSON)
                .content(payload))
        .andExpect(status().isAccepted())
        .andExpect(jsonPath("$.requestId").value(createdRequestId))
        .andExpect(jsonPath("$.reference").value(createdReference))
        .andExpect(jsonPath("$.status").value("REJECTED"))
        .andExpect(jsonPath("$.processed").value(true))
        .andExpect(jsonPath("$.sessionStatus").value("REJECTED"));

    var logs = webhookLogRepository.findAll();
    assertFalse(logs.isEmpty(), "Webhook log should be persisted");
    assertTrue(logs.get(0).isSignatureValid(), "Signature should be valid");

    System.out.println("[E2E] Webhook processed for session " + createdRequestId);
  }

  @Test
  @Order(6)
  @DisplayName("6. Reverse non-existent transaction — should return 404")
  void reverseNonExistentTransaction() throws Exception {
    assumeTrue(createdReference != null, "Step 1 must have run first");

    mockMvc
        .perform(
            post("/api/v1/payments/transactions/99999999/reverse")
                .with(jwt().jwt(builder -> builder.tokenValue(generateToken())))
                .contentType(MediaType.APPLICATION_JSON))
        .andExpect(status().isNotFound())
        .andExpect(content().contentTypeCompatibleWith("application/problem+json"));

    System.out.println("[E2E] Reverse on non-existent transaction — 404 as expected");
  }

  @Test
  @Order(7)
  @DisplayName("7. Cancel already cancelled session — should return 409")
  void cancelAlreadyCancelledSession() throws Exception {
    assumeTrue(createdReference != null && createdRequestId > 0, "Step 1 must have run first");

    mockMvc
        .perform(
            post("/api/v1/payments/sessions/" + createdReference + "/cancel")
                .with(jwt().jwt(builder -> builder.tokenValue(generateToken())))
                .contentType(MediaType.APPLICATION_JSON))
        .andExpect(status().isConflict())
        .andExpect(content().contentTypeCompatibleWith("application/problem+json"));

    System.out.println("[E2E] Cancel on already cancelled session — 409 as expected");
  }
}
