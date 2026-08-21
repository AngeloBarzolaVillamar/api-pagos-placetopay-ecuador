package com.placetopay.payments.api;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.okJson;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathMatching;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.client.WireMock;
import com.placetopay.payments.infrastructure.persistence.PaymentAutopayRepository;
import com.placetopay.payments.infrastructure.persistence.PaymentSessionEntity;
import com.placetopay.payments.infrastructure.persistence.PaymentSessionRepository;
import com.placetopay.payments.infrastructure.persistence.PaymentSubscriptionRepository;
import com.placetopay.payments.infrastructure.persistence.PaymentTransactionRepository;
import com.placetopay.payments.infrastructure.persistence.TransactionActionRepository;
import com.placetopay.payments.test.InMemoryIdempotencyAdapter;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.OffsetDateTime;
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
 * Integration test for POST/GET /api/v1/payments/sessions.
 *
 * <p>Uses MockMvc with real Spring context, WireMock for PlacetoPay API stubbing,
 * and Testcontainers PostgreSQL for persistence verification.
 */
@SpringBootTest
@ActiveProfiles("testcontainers")
@DisplayName("PaymentSessionController — POST/GET /api/v1/payments/sessions")
class PaymentSessionControllerIntegrationTest {

  private static WireMockServer wireMockServer;

  @DynamicPropertySource
  static void configureWireMock(DynamicPropertyRegistry registry) {
    wireMockServer = new WireMockServer(wireMockConfig().dynamicPort());
    wireMockServer.start();
    registry.add("placetopay.base-url", () -> wireMockServer.baseUrl());
  }

  @Autowired private WebApplicationContext webApplicationContext;
  @Autowired private FilterChainProxy springSecurityFilterChain;
  @Autowired private JwtEncoder jwtEncoder;
  @Autowired private PaymentSessionRepository sessionRepository;
  @Autowired private PaymentAutopayRepository autopayRepository;
  @Autowired private PaymentTransactionRepository transactionRepository;
  @Autowired private TransactionActionRepository transactionActionRepository;
  @Autowired private PaymentSubscriptionRepository subscriptionRepository;
  @Autowired private InMemoryIdempotencyAdapter idempotencyAdapter;

  private MockMvc mockMvc;

  /** Inserts a session entity directly into the DB for GET endpoint tests. */
  private PaymentSessionEntity insertSession(
      String reference, Long requestId, String status, String processUrl) {
    OffsetDateTime now = OffsetDateTime.now();
    PaymentSessionEntity entity =
        PaymentSessionEntity.builder()
            .id(java.util.UUID.randomUUID())
            .requestId(requestId)
            .merchantReference(reference)
            .sessionType("PAYMENT")
            .status(status)
            .processUrl(processUrl)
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
    return sessionRepository.save(entity);
  }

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
    autopayRepository.deleteAll();
    subscriptionRepository.deleteAll();
    sessionRepository.deleteAll();
    idempotencyAdapter.clear();
  }

  @Test
  @DisplayName("creates session, persists, and returns 201 with processUrl")
  void createSessionSuccess() throws Exception {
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
                        "date": "2026-08-18T10:00:00-05:00"
                      },
                      "requestId": 42,
                      "processUrl": "https://checkout-test.placetopay.ec/session/42/abc123"
                    }
                    """)));

    String requestBody =
        """
        {
          "reference": "ORDER-IT-001",
          "currency": "USD",
          "amount": 100.00,
          "description": "Integration test payment",
          "returnUrl": "https://example.com/return",
          "cancelUrl": "https://example.com/cancel",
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
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.id").exists())
        .andExpect(jsonPath("$.requestId").value(42))
        .andExpect(jsonPath("$.reference").value("ORDER-IT-001"))
        .andExpect(jsonPath("$.status").value("PENDING"))
        .andExpect(
            jsonPath("$.processUrl").value("https://checkout-test.placetopay.ec/session/42/abc123"))
        .andExpect(header().exists("Location"));

    var saved = sessionRepository.findByMerchantReference("ORDER-IT-001");
    org.junit.jupiter.api.Assertions.assertTrue(saved.isPresent());
    org.junit.jupiter.api.Assertions.assertEquals(42L, saved.get().getRequestId());
  }

  @Test
  @DisplayName("returns 400 when required fields are missing")
  void createSessionValidationFails() throws Exception {
    String requestBody = "{\"reference\":\"\", \"currency\":\"USD\"}";

    mockMvc
        .perform(
            post("/api/v1/payments/sessions")
                .with(jwt().jwt(builder -> builder.tokenValue(generateToken())))
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestBody))
        .andExpect(status().isBadRequest())
        .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
        .andExpect(jsonPath("$.title").value("Validation Error"))
        .andExpect(jsonPath("$.fieldErrors").exists());
  }

  @Test
  @DisplayName("returns 401 when no auth token is provided")
  void createSessionUnauthenticated() throws Exception {
    mockMvc
        .perform(
            post("/api/v1/payments/sessions")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"reference\":\"ORDER-001\"}"))
        .andExpect(status().isUnauthorized())
        .andExpect(content().contentTypeCompatibleWith("application/problem+json"));
  }

  @Test
  @DisplayName("returns 502 when PlacetoPay returns FAILED status")
  void createSessionGatewayRejects() throws Exception {
    wireMockServer.stubFor(
        WireMock.post(urlEqualTo("/api/session"))
            .willReturn(
                okJson(
                    """
                    {
                      "status": {
                        "status": "FAILED",
                        "reason": "100",
                        "message": "Invalid amount",
                        "date": "2026-08-18T10:00:00-05:00"
                      },
                      "requestId": null,
                      "processUrl": null
                    }
                    """)));

    String requestBody =
        """
        {
          "reference": "ORDER-IT-FAIL",
          "currency": "USD",
          "amount": 100.00,
          "description": "Should fail",
          "returnUrl": "https://example.com/return",
          "ipAddress": "127.0.0.1",
          "userAgent": "TestAgent/1.0"
        }
        """;

    mockMvc
        .perform(
            post("/api/v1/payments/sessions")
                .with(jwt().jwt(builder -> builder.tokenValue(generateToken())))
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestBody))
        .andExpect(status().isBadGateway())
        .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
        .andExpect(jsonPath("$.title").value("Gateway Error"));

    var saved = sessionRepository.findByMerchantReference("ORDER-IT-FAIL");
    org.junit.jupiter.api.Assertions.assertTrue(saved.isEmpty());
  }

  @Test
  @DisplayName("returns 502 when PlacetoPay returns 400 error")
  void createSessionGateway400() throws Exception {
    wireMockServer.stubFor(
        WireMock.post(urlEqualTo("/api/session"))
            .willReturn(
                aResponse()
                    .withStatus(400)
                    .withHeader("Content-Type", "application/json")
                    .withBody(
                        "{\"status\":{\"status\":\"FAILED\",\"reason\":\"100\",\"message\":\"Bad"
                            + " request\"}}")));

    String requestBody =
        """
        {
          "reference": "ORDER-IT-400",
          "currency": "USD",
          "amount": 100.00,
          "description": "Should get 400",
          "returnUrl": "https://example.com/return",
          "ipAddress": "127.0.0.1",
          "userAgent": "TestAgent/1.0"
        }
        """;

    mockMvc
        .perform(
            post("/api/v1/payments/sessions")
                .with(jwt().jwt(builder -> builder.tokenValue(generateToken())))
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestBody))
        .andExpect(status().isBadGateway())
        .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
        .andExpect(jsonPath("$.title").value("Gateway Error"));
  }

  // --- Idempotency tests ---

  @Test
  @DisplayName("duplicate request with same reference returns 409 and creates only one session")
  void createSessionDuplicateReturns409() throws Exception {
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
                        "date": "2026-08-18T10:00:00-05:00"
                      },
                      "requestId": 77,
                      "processUrl": "https://checkout-test.placetopay.ec/session/77/def456"
                    }
                    """)));

    String requestBody =
        """
        {
          "reference": "ORDER-IDEM-001",
          "currency": "USD",
          "amount": 50.00,
          "description": "Idempotency test",
          "returnUrl": "https://example.com/return",
          "ipAddress": "127.0.0.1",
          "userAgent": "TestAgent/1.0"
        }
        """;

    // First request — should succeed
    mockMvc
        .perform(
            post("/api/v1/payments/sessions")
                .with(jwt().jwt(builder -> builder.tokenValue(generateToken())))
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestBody))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.requestId").value(77));

    // Second request with same reference — should return 409
    mockMvc
        .perform(
            post("/api/v1/payments/sessions")
                .with(jwt().jwt(builder -> builder.tokenValue(generateToken())))
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestBody))
        .andExpect(status().isConflict())
        .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
        .andExpect(jsonPath("$.title").value("Conflict"))
        .andExpect(jsonPath("$.reference").value("ORDER-IDEM-001"));

    // Verify only one session was persisted
    var sessions = sessionRepository.findAll();
    long count =
        sessions.stream()
            .filter(s -> "ORDER-IDEM-001".equals(s.getMerchantReference()))
            .count();
    org.junit.jupiter.api.Assertions.assertEquals(1, count);

    // Verify PlacetoPay was called only once
    wireMockServer.verify(1, postRequestedFor(urlEqualTo("/api/session")));
  }

  @Test
  @DisplayName("gateway failure releases idempotency lock allowing retry")
  void createSessionGatewayFailureReleasesLock() throws Exception {
    // First call — gateway returns FAILED
    wireMockServer.stubFor(
        WireMock.post(urlEqualTo("/api/session"))
            .willReturn(
                okJson(
                    """
                    {
                      "status": {
                        "status": "FAILED",
                        "reason": "100",
                        "message": "Invalid amount",
                        "date": "2026-08-18T10:00:00-05:00"
                      },
                      "requestId": null,
                      "processUrl": null
                    }
                    """)));

    String requestBody =
        """
        {
          "reference": "ORDER-IDEM-RETRY",
          "currency": "USD",
          "amount": 100.00,
          "description": "Retry test",
          "returnUrl": "https://example.com/return",
          "ipAddress": "127.0.0.1",
          "userAgent": "TestAgent/1.0"
        }
        """;

    // First request — fails with 502
    mockMvc
        .perform(
            post("/api/v1/payments/sessions")
                .with(jwt().jwt(builder -> builder.tokenValue(generateToken())))
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestBody))
        .andExpect(status().isBadGateway());

    // Now stub gateway to return OK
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
                        "date": "2026-08-18T10:00:00-05:00"
                      },
                      "requestId": 88,
                      "processUrl": "https://checkout-test.placetopay.ec/session/88/xyz"
                    }
                    """)));

    // Retry with same reference — should succeed because lock was released
    mockMvc
        .perform(
            post("/api/v1/payments/sessions")
                .with(jwt().jwt(builder -> builder.tokenValue(generateToken())))
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestBody))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.requestId").value(88))
        .andExpect(jsonPath("$.reference").value("ORDER-IDEM-RETRY"));

    // Verify session was persisted on retry
    var saved = sessionRepository.findByMerchantReference("ORDER-IDEM-RETRY");
    org.junit.jupiter.api.Assertions.assertTrue(saved.isPresent());
    org.junit.jupiter.api.Assertions.assertEquals(88L, saved.get().getRequestId());
  }

  // --- GET /api/v1/payments/sessions/{reference} ---

  @Test
  @DisplayName("GET PENDING session refreshes from PlacetoPay and returns 200")
  void getSessionPendingRefreshesFromGateway() throws Exception {
    insertSession("ORDER-GET-001", 99L, "PENDING", "https://checkout-test.placetopay.ec/session/99/abc");

    wireMockServer.stubFor(
        WireMock.post(urlEqualTo("/api/session/99"))
            .willReturn(
                okJson(
                    """
                    {
                      "requestId": 99,
                      "status": {
                        "status": "APPROVED",
                        "reason": "00",
                        "message": "Approved",
                        "date": "2026-08-18T11:00:00-05:00"
                      },
                      "request": null,
                      "payment": [
                        {
                          "status": {"status": "APPROVED", "reason": "00", "message": "Approved", "date": "2026-08-18T11:00:00-05:00"},
                          "internalReference": 12345,
                          "reference": "ORDER-GET-001",
                          "paymentMethod": "visa",
                          "paymentMethodName": "Visa",
                          "issuerName": "Banco Pichincha",
                          "franchise": "PS_VS",
                          "authorization": "AUTH123",
                          "receipt": "R001",
                          "refunded": false,
                          "amount": null
                        }
                      ],
                      "subscription": null
                    }
                    """)));

    mockMvc
        .perform(
            get("/api/v1/payments/sessions/ORDER-GET-001")
                .with(jwt().jwt(builder -> builder.tokenValue(generateToken()))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.reference").value("ORDER-GET-001"))
        .andExpect(jsonPath("$.status").value("APPROVED"))
        .andExpect(jsonPath("$.statusReason").value("00"))
        .andExpect(jsonPath("$.statusMessage").value("Approved"))
        .andExpect(jsonPath("$.requestId").value(99))
        .andExpect(jsonPath("$.currency").value("USD"))
        .andExpect(jsonPath("$.amount").value(100.00));

    var updated = sessionRepository.findByMerchantReference("ORDER-GET-001");
    org.junit.jupiter.api.Assertions.assertTrue(updated.isPresent());
    org.junit.jupiter.api.Assertions.assertEquals("APPROVED", updated.get().getStatus());
  }

  @Test
  @DisplayName("GET APPROVED session returns from DB without calling PlacetoPay")
  void getSessionApprovedReturnsFromDb() throws Exception {
    insertSession("ORDER-GET-002", 100L, "APPROVED", "https://checkout-test.placetopay.ec/session/100/xyz");

    mockMvc
        .perform(
            get("/api/v1/payments/sessions/ORDER-GET-002")
                .with(jwt().jwt(builder -> builder.tokenValue(generateToken()))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.reference").value("ORDER-GET-002"))
        .andExpect(jsonPath("$.status").value("APPROVED"))
        .andExpect(jsonPath("$.requestId").value(100));

    // Verify PlacetoPay was NOT called for query
    wireMockServer.verify(
        0, postRequestedFor(urlEqualTo("/api/session/100")));
  }

  @Test
  @DisplayName("GET non-existent session returns 404")
  void getSessionNotFound() throws Exception {
    mockMvc
        .perform(
            get("/api/v1/payments/sessions/NON-EXISTENT")
                .with(jwt().jwt(builder -> builder.tokenValue(generateToken()))))
        .andExpect(status().isNotFound())
        .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
        .andExpect(jsonPath("$.title").value("Not Found"))
        .andExpect(jsonPath("$.reference").value("NON-EXISTENT"));
  }

  @Test
  @DisplayName("GET without auth token returns 401")
  void getSessionUnauthenticated() throws Exception {
    mockMvc
        .perform(get("/api/v1/payments/sessions/ORDER-001"))
        .andExpect(status().isUnauthorized())
        .andExpect(content().contentTypeCompatibleWith("application/problem+json"));
  }

  // --- POST /api/v1/payments/sessions/{reference}/cancel ---

  @Test
  @DisplayName("POST cancel PENDING session calls PlacetoPay and returns 200 with REJECTED status")
  void cancelPendingSessionSuccess() throws Exception {
    insertSession("ORDER-CANCEL-001", 55L, "PENDING", "https://checkout-test.placetopay.ec/session/55/abc");

    wireMockServer.stubFor(
        WireMock.post(urlEqualTo("/api/session/55/cancel"))
            .willReturn(
                okJson(
                    """
                    {
                      "status": {
                        "status": "OK",
                        "reason": "00",
                        "message": "Session cancelled successfully",
                        "date": "2026-08-19T09:00:00-05:00"
                      },
                      "session": {
                        "requestId": 55,
                        "status": {
                          "status": "REJECTED",
                          "reason": "MC",
                          "message": "Session cancelled by merchant",
                          "date": "2026-08-19T09:00:00-05:00"
                        },
                        "request": null,
                        "payment": null,
                        "subscription": null
                      }
                    }
                    """)));

    mockMvc
        .perform(
            post("/api/v1/payments/sessions/ORDER-CANCEL-001/cancel")
                .with(jwt().jwt(builder -> builder.tokenValue(generateToken()))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.reference").value("ORDER-CANCEL-001"))
        .andExpect(jsonPath("$.status").value("REJECTED"))
        .andExpect(jsonPath("$.statusReason").value("MC"))
        .andExpect(jsonPath("$.statusMessage").value("Session cancelled by merchant"))
        .andExpect(jsonPath("$.requestId").value(55));

    var updated = sessionRepository.findByMerchantReference("ORDER-CANCEL-001");
    org.junit.jupiter.api.Assertions.assertTrue(updated.isPresent());
    org.junit.jupiter.api.Assertions.assertEquals("REJECTED", updated.get().getStatus());
  }

  @Test
  @DisplayName("POST cancel non-pending session returns 409")
  void cancelNonPendingReturns409() throws Exception {
    insertSession("ORDER-CANCEL-002", 66L, "APPROVED", "https://checkout-test.placetopay.ec/session/66/xyz");

    mockMvc
        .perform(
            post("/api/v1/payments/sessions/ORDER-CANCEL-002/cancel")
                .with(jwt().jwt(builder -> builder.tokenValue(generateToken()))))
        .andExpect(status().isConflict())
        .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
        .andExpect(jsonPath("$.title").value("Conflict"))
        .andExpect(jsonPath("$.reference").value("ORDER-CANCEL-002"))
        .andExpect(jsonPath("$.currentStatus").value("APPROVED"));

    // Verify PlacetoPay was NOT called for cancel
    wireMockServer.verify(
        0, postRequestedFor(urlEqualTo("/api/session/66/cancel")));
  }

  @Test
  @DisplayName("POST cancel non-existent session returns 404")
  void cancelNotFoundReturns404() throws Exception {
    mockMvc
        .perform(
            post("/api/v1/payments/sessions/NON-EXISTENT-CANCEL/cancel")
                .with(jwt().jwt(builder -> builder.tokenValue(generateToken()))))
        .andExpect(status().isNotFound())
        .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
        .andExpect(jsonPath("$.title").value("Not Found"))
        .andExpect(jsonPath("$.reference").value("NON-EXISTENT-CANCEL"));
  }

  @Test
  @DisplayName("POST cancel without auth token returns 401")
  void cancelUnauthenticated() throws Exception {
    mockMvc
        .perform(post("/api/v1/payments/sessions/ORDER-001/cancel"))
        .andExpect(status().isUnauthorized())
        .andExpect(content().contentTypeCompatibleWith("application/problem+json"));
  }

  @Test
  @DisplayName("POST cancel when PlacetoPay returns FAILED status returns 502")
  void cancelGatewayRejects() throws Exception {
    insertSession("ORDER-CANCEL-FAIL", 77L, "PENDING", "https://checkout-test.placetopay.ec/session/77/abc");

    wireMockServer.stubFor(
        WireMock.post(urlEqualTo("/api/session/77/cancel"))
            .willReturn(
                okJson(
                    """
                    {
                      "status": {
                        "status": "FAILED",
                        "reason": "100",
                        "message": "Cannot cancel session",
                        "date": "2026-08-19T09:00:00-05:00"
                      },
                      "session": null
                    }
                    """)));

    mockMvc
        .perform(
            post("/api/v1/payments/sessions/ORDER-CANCEL-FAIL/cancel")
                .with(jwt().jwt(builder -> builder.tokenValue(generateToken()))))
        .andExpect(status().isBadGateway())
        .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
        .andExpect(jsonPath("$.title").value("Gateway Error"));

    // Verify session status was NOT changed in DB
    var unchanged = sessionRepository.findByMerchantReference("ORDER-CANCEL-FAIL");
    org.junit.jupiter.api.Assertions.assertTrue(unchanged.isPresent());
    org.junit.jupiter.api.Assertions.assertEquals("PENDING", unchanged.get().getStatus());
  }

  @Test
  @DisplayName("POST cancel session with null requestId returns 502")
  void cancelSessionWithNullRequestIdReturns502() throws Exception {
    insertSession("ORDER-CANCEL-NO-REQ", null, "PENDING", null);

    mockMvc
        .perform(
            post("/api/v1/payments/sessions/ORDER-CANCEL-NO-REQ/cancel")
                .with(jwt().jwt(builder -> builder.tokenValue(generateToken()))))
        .andExpect(status().isBadGateway())
        .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
        .andExpect(jsonPath("$.title").value("Gateway Error"));

    // Verify PlacetoPay was NOT called
    wireMockServer.verify(
        0, postRequestedFor(urlPathMatching("/api/session/.*/cancel")));
  }

  // ─── Sprint 4: Partial, Recurring, Dispersion ───

  @Test
  @DisplayName("creates session with allowPartial=true, persists, and returns 201")
  void createSessionWithAllowPartial() throws Exception {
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
                        "date": "2026-08-19T10:00:00-05:00"
                      },
                      "requestId": 100,
                      "processUrl": "https://checkout-test.placetopay.ec/session/100/partial"
                    }
                    """)));

    String requestBody =
        """
        {
          "reference": "ORDER-PARTIAL-001",
          "currency": "USD",
          "amount": 500.00,
          "description": "Partial payment test",
          "allowPartial": true,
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
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.requestId").value(100))
        .andExpect(jsonPath("$.reference").value("ORDER-PARTIAL-001"))
        .andExpect(jsonPath("$.status").value("PENDING"));

    var saved = sessionRepository.findByMerchantReference("ORDER-PARTIAL-001");
    org.junit.jupiter.api.Assertions.assertTrue(saved.isPresent());
    org.junit.jupiter.api.Assertions.assertTrue(saved.get().isAllowPartial());
  }

  @Test
  @DisplayName("creates session with recurring payment config, persists, and returns 201")
  void createSessionWithRecurring() throws Exception {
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
                        "date": "2026-08-19T10:00:00-05:00"
                      },
                      "requestId": 200,
                      "processUrl": "https://checkout-test.placetopay.ec/session/200/recurring"
                    }
                    """)));

    String requestBody =
        """
        {
          "reference": "ORDER-RECURRING-001",
          "currency": "USD",
          "amount": 50.00,
          "description": "Monthly subscription",
          "recurring": {
            "periodicity": "M",
            "interval": 1,
            "maxPeriods": 12,
            "dueDate": "2027-08-19"
          },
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
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.requestId").value(200))
        .andExpect(jsonPath("$.reference").value("ORDER-RECURRING-001"))
        .andExpect(jsonPath("$.status").value("PENDING"));

    var saved = sessionRepository.findByMerchantReference("ORDER-RECURRING-001");
    org.junit.jupiter.api.Assertions.assertTrue(saved.isPresent());
    org.junit.jupiter.api.Assertions.assertNotNull(saved.get().getRecurringData());
    org.junit.jupiter.api.Assertions.assertTrue(saved.get().getRecurringData().contains("M"));
  }

  @Test
  @DisplayName("creates session with dispersion entries, persists, and returns 201")
  void createSessionWithDispersion() throws Exception {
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
                        "date": "2026-08-19T10:00:00-05:00"
                      },
                      "requestId": 300,
                      "processUrl": "https://checkout-test.placetopay.ec/session/300/dispersion"
                    }
                    """)));

    String requestBody =
        """
        {
          "reference": "ORDER-DISPERSION-001",
          "currency": "USD",
          "amount": 1000.00,
          "description": "Split payment test",
          "dispersion": [
            {
              "agreement": "1299",
              "agreementType": "MERCHANT",
              "amount": {
                "currency": "USD",
                "total": 800.00
              }
            },
            {
              "agreement": "1300",
              "agreementType": "MERCHANT",
              "amount": {
                "currency": "USD",
                "total": 200.00
              }
            }
          ],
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
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.requestId").value(300))
        .andExpect(jsonPath("$.reference").value("ORDER-DISPERSION-001"))
        .andExpect(jsonPath("$.status").value("PENDING"));

    var saved = sessionRepository.findByMerchantReference("ORDER-DISPERSION-001");
    org.junit.jupiter.api.Assertions.assertTrue(saved.isPresent());
    org.junit.jupiter.api.Assertions.assertNotNull(saved.get().getDispersionData());
    org.junit.jupiter.api.Assertions.assertTrue(saved.get().getDispersionData().contains("1299"));
    org.junit.jupiter.api.Assertions.assertTrue(saved.get().getDispersionData().contains("1300"));
  }

  @Test
  @DisplayName("returns 400 when recurring.periodicity is blank")
  void createSessionRecurringValidationFails() throws Exception {
    String requestBody =
        """
        {
          "reference": "ORDER-RECURRING-FAIL",
          "currency": "USD",
          "amount": 50.00,
          "recurring": {
            "periodicity": "",
            "interval": 1
          },
          "returnUrl": "https://example.com/return",
          "ipAddress": "127.0.0.1",
          "userAgent": "TestAgent/1.0"
        }
        """;

    mockMvc
        .perform(
            post("/api/v1/payments/sessions")
                .with(jwt().jwt(builder -> builder.tokenValue(generateToken())))
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestBody))
        .andExpect(status().isBadRequest())
        .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
        .andExpect(jsonPath("$.fieldErrors").exists());
  }

  // ─── Sprint 5: Preauthorization (CHECKIN) ───

  @Test
  @DisplayName("creates CHECKIN session with type=checkin, persists, and returns 201")
  void createCheckinSessionSuccess() throws Exception {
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
                        "date": "2026-08-19T10:00:00-05:00"
                      },
                      "requestId": 500,
                      "processUrl": "https://checkout-test.placetopay.ec/session/500/checkin"
                    }
                    """)));

    String requestBody =
        """
        {
          "reference": "ORDER-CHECKIN-001",
          "currency": "USD",
          "amount": 200.00,
          "description": "Preauthorization test",
          "type": "checkin",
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
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.requestId").value(500))
        .andExpect(jsonPath("$.reference").value("ORDER-CHECKIN-001"))
        .andExpect(jsonPath("$.status").value("PENDING"))
        .andExpect(
            jsonPath("$.processUrl").value("https://checkout-test.placetopay.ec/session/500/checkin"));

    var saved = sessionRepository.findByMerchantReference("ORDER-CHECKIN-001");
    org.junit.jupiter.api.Assertions.assertTrue(saved.isPresent());
    org.junit.jupiter.api.Assertions.assertEquals("CHECKIN", saved.get().getSessionType());
    org.junit.jupiter.api.Assertions.assertEquals(500L, saved.get().getRequestId());

    wireMockServer.verify(
        1,
        postRequestedFor(urlEqualTo("/api/session"))
            .withRequestBody(
                com.github.tomakehurst.wiremock.client.WireMock.matchingJsonPath(
                    "$.type", com.github.tomakehurst.wiremock.client.WireMock.equalTo("checkin"))));
  }

  @Test
  @DisplayName("creates session without type defaults to PAYMENT, persists, and returns 201")
  void createSessionWithoutTypeDefaultsToPayment() throws Exception {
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
                        "date": "2026-08-19T10:00:00-05:00"
                      },
                      "requestId": 501,
                      "processUrl": "https://checkout-test.placetopay.ec/session/501/payment"
                    }
                    """)));

    String requestBody =
        """
        {
          "reference": "ORDER-PAYMENT-DEFAULT-TYPE",
          "currency": "USD",
          "amount": 150.00,
          "description": "Standard payment without type",
          "returnUrl": "https://example.com/return",
          "ipAddress": "127.0.0.1",
          "userAgent": "TestAgent/1.0"
        }
        """;

    mockMvc
        .perform(
            post("/api/v1/payments/sessions")
                .with(jwt().jwt(builder -> builder.tokenValue(generateToken())))
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestBody))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.requestId").value(501))
        .andExpect(jsonPath("$.status").value("PENDING"));

    var saved = sessionRepository.findByMerchantReference("ORDER-PAYMENT-DEFAULT-TYPE");
    org.junit.jupiter.api.Assertions.assertTrue(saved.isPresent());
    org.junit.jupiter.api.Assertions.assertEquals("PAYMENT", saved.get().getSessionType());
  }

  @Test
  @DisplayName("returns 400 when type is invalid (not 'checkin')")
  void createSessionInvalidTypeReturns400() throws Exception {
    String requestBody =
        """
        {
          "reference": "ORDER-INVALID-TYPE",
          "currency": "USD",
          "amount": 100.00,
          "type": "invalid",
          "returnUrl": "https://example.com/return",
          "ipAddress": "127.0.0.1",
          "userAgent": "TestAgent/1.0"
        }
        """;

    mockMvc
        .perform(
            post("/api/v1/payments/sessions")
                .with(jwt().jwt(builder -> builder.tokenValue(generateToken())))
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestBody))
        .andExpect(status().isBadRequest())
        .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
        .andExpect(jsonPath("$.fieldErrors").exists());
  }

  // ─── Sprint 6: Subscription sessions ───

  @Test
  @DisplayName("creates subscription session with subscription.reference, persists subscriptionData, returns 201")
  void createSubscriptionSessionSuccess() throws Exception {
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
                        "date": "2026-08-19T10:00:00-05:00"
                      },
                      "requestId": 600,
                      "processUrl": "https://checkout-test.placetopay.ec/session/600/sub"
                    }
                    """)));

    String requestBody =
        """
        {
          "reference": "ORDER-SUB-001",
          "currency": "USD",
          "amount": 0,
          "description": "Subscription tokenization",
          "subscription": {
            "reference": "SUB-REF-001",
            "description": "Monthly gym membership"
          },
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
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.requestId").value(600))
        .andExpect(jsonPath("$.reference").value("ORDER-SUB-001"))
        .andExpect(jsonPath("$.status").value("PENDING"))
        .andExpect(
            jsonPath("$.processUrl").value("https://checkout-test.placetopay.ec/session/600/sub"));

    var saved = sessionRepository.findByMerchantReference("ORDER-SUB-001");
    org.junit.jupiter.api.Assertions.assertTrue(saved.isPresent());
    org.junit.jupiter.api.Assertions.assertNotNull(saved.get().getSubscriptionData());
    org.junit.jupiter.api.Assertions.assertTrue(saved.get().getSubscriptionData().contains("SUB-REF-001"));

    // Verify PlacetoPay received the subscription block in the request
    wireMockServer.verify(
        1,
        postRequestedFor(urlEqualTo("/api/session"))
            .withRequestBody(
                com.github.tomakehurst.wiremock.client.WireMock.matchingJsonPath(
                    "$.subscription.reference",
                    com.github.tomakehurst.wiremock.client.WireMock.equalTo("SUB-REF-001"))));
  }

  @Test
  @DisplayName("returns 400 when subscription.reference is blank")
  void createSubscriptionSessionValidationFails() throws Exception {
    String requestBody =
        """
        {
          "reference": "ORDER-SUB-FAIL",
          "currency": "USD",
          "amount": 0,
          "description": "Invalid subscription",
          "subscription": {
            "reference": "",
            "description": "Missing ref"
          },
          "returnUrl": "https://example.com/return",
          "ipAddress": "127.0.0.1",
          "userAgent": "TestAgent/1.0"
        }
        """;

    mockMvc
        .perform(
            post("/api/v1/payments/sessions")
                .with(jwt().jwt(builder -> builder.tokenValue(generateToken())))
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestBody))
        .andExpect(status().isBadRequest())
        .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
        .andExpect(jsonPath("$.fieldErrors").exists());
  }

  @Test
  @DisplayName("GET PENDING subscription session refreshes from PlacetoPay, persists subscription token, returns 200 with subscriptions array")
  void getSubscriptionSessionRefreshesAndPersistsToken() throws Exception {
    insertSession("ORDER-SUB-GET-001", 700L, "PENDING", "https://checkout-test.placetopay.ec/session/700/sub");

    // Mark the session as having subscriptionData so GetPaymentSessionUseCase queries subscriptions
    var sessionEntity = sessionRepository.findByMerchantReference("ORDER-SUB-GET-001").orElseThrow();
    sessionEntity.setSubscriptionData("{\"reference\":\"SUB-REF-GET-001\",\"description\":\"Test sub\"}");
    sessionRepository.save(sessionEntity);

    wireMockServer.stubFor(
        WireMock.post(urlEqualTo("/api/session/700"))
            .willReturn(
                okJson(
                    """
                    {
                      "requestId": 700,
                      "status": {
                        "status": "APPROVED",
                        "reason": "00",
                        "message": "Approved",
                        "date": "2026-08-19T11:00:00-05:00"
                      },
                      "request": null,
                      "payment": null,
                      "subscription": {
                        "status": {
                          "status": "OK",
                          "reason": "00",
                          "message": "Subscription tokenized",
                          "date": "2026-08-19T11:00:00-05:00"
                        },
                        "type": "token",
                        "instrument": [
                          {"keyword": "token", "value": "a3bfc8e2afb9ac5583922eccd6d2061c1b0592b099f04e352a894f37ae51cf1a", "displayOn": "none"},
                          {"keyword": "subtoken", "value": "8740257204881111", "displayOn": "none"},
                          {"keyword": "franchise", "value": "visa", "displayOn": "none"},
                          {"keyword": "franchiseName", "value": "Visa", "displayOn": "none"},
                          {"keyword": "issuerName", "value": "JPMORGAN CHASE BANK, N.A.", "displayOn": "none"},
                          {"keyword": "lastDigits", "value": "1111", "displayOn": "none"},
                          {"keyword": "validUntil", "value": "2029-12-31", "displayOn": "none"}
                        ]
                      }
                    }
                    """)));

    mockMvc
        .perform(
            get("/api/v1/payments/sessions/ORDER-SUB-GET-001")
                .with(jwt().jwt(builder -> builder.tokenValue(generateToken()))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.reference").value("ORDER-SUB-GET-001"))
        .andExpect(jsonPath("$.status").value("APPROVED"))
        .andExpect(jsonPath("$.requestId").value(700))
        .andExpect(jsonPath("$.subscriptions").exists())
        .andExpect(jsonPath("$.subscriptions[0].token").value("a3bfc8e2afb9ac5583922eccd6d2061c1b0592b099f04e352a894f37ae51cf1a"))
        .andExpect(jsonPath("$.subscriptions[0].subtoken").value("8740257204881111"))
        .andExpect(jsonPath("$.subscriptions[0].franchise").value("visa"))
        .andExpect(jsonPath("$.subscriptions[0].lastDigits").value("1111"));

    // Verify subscription was persisted in payment_subscription table
    var subs = subscriptionRepository.findByPaymentSessionId(sessionEntity.getId());
    org.junit.jupiter.api.Assertions.assertEquals(1, subs.size());
    org.junit.jupiter.api.Assertions.assertEquals("a3bfc8e2afb9ac5583922eccd6d2061c1b0592b099f04e352a894f37ae51cf1a", subs.get(0).getToken());
    org.junit.jupiter.api.Assertions.assertEquals("visa", subs.get(0).getFranchise());
    org.junit.jupiter.api.Assertions.assertEquals("1111", subs.get(0).getLastDigits());

    // Verify session status was updated to APPROVED
    var updated = sessionRepository.findByMerchantReference("ORDER-SUB-GET-001");
    org.junit.jupiter.api.Assertions.assertTrue(updated.isPresent());
    org.junit.jupiter.api.Assertions.assertEquals("APPROVED", updated.get().getStatus());
  }

  @Test
  @DisplayName("GET APPROVED subscription session returns from DB with subscriptions array (empty if none persisted)")
  void getApprovedSubscriptionSessionReturnsFromDb() throws Exception {
    insertSession("ORDER-SUB-GET-002", 800L, "APPROVED", "https://checkout-test.placetopay.ec/session/800/sub");

    mockMvc
        .perform(
            get("/api/v1/payments/sessions/ORDER-SUB-GET-002")
                .with(jwt().jwt(builder -> builder.tokenValue(generateToken()))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.reference").value("ORDER-SUB-GET-002"))
        .andExpect(jsonPath("$.status").value("APPROVED"))
        .andExpect(jsonPath("$.subscriptions").exists())
        .andExpect(jsonPath("$.subscriptions").isEmpty());

    // Verify PlacetoPay was NOT called for query
    wireMockServer.verify(
        0, postRequestedFor(urlEqualTo("/api/session/800")));
  }

  // ─── T-028: Payment with subscribe=true ───

  @Test
  @DisplayName("creates payment+subscribe session with subscribe=true, persists subscribe=true, returns 201")
  void createPaymentWithSubscribeSuccess() throws Exception {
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
                        "date": "2026-08-19T10:00:00-05:00"
                      },
                      "requestId": 900,
                      "processUrl": "https://checkout-test.placetopay.ec/session/900/sub-pay"
                    }
                    """)));

    String requestBody =
        """
        {
          "reference": "ORDER-SUBSCRIBE-001",
          "currency": "USD",
          "amount": 150.00,
          "description": "Payment with tokenization",
          "subscribe": true,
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
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.requestId").value(900))
        .andExpect(jsonPath("$.reference").value("ORDER-SUBSCRIBE-001"))
        .andExpect(jsonPath("$.status").value("PENDING"))
        .andExpect(
            jsonPath("$.processUrl").value("https://checkout-test.placetopay.ec/session/900/sub-pay"));

    var saved = sessionRepository.findByMerchantReference("ORDER-SUBSCRIBE-001");
    org.junit.jupiter.api.Assertions.assertTrue(saved.isPresent());
    org.junit.jupiter.api.Assertions.assertTrue(saved.get().isSubscribe());

    // Verify PlacetoPay received payment.subscribe=true in the request
    wireMockServer.verify(
        1,
        postRequestedFor(urlEqualTo("/api/session"))
            .withRequestBody(
                com.github.tomakehurst.wiremock.client.WireMock.matchingJsonPath(
                    "$.payment.subscribe",
                    com.github.tomakehurst.wiremock.client.WireMock.equalTo("true"))));
  }

  @Test
  @DisplayName("GET PENDING payment+subscribe session refreshes from PlacetoPay, persists both payment and subscription token")
  void getPaymentWithSubscribeRefreshesAndPersistsBoth() throws Exception {
    insertSession("ORDER-SUBSCRIBE-GET-001", 901L, "PENDING", "https://checkout-test.placetopay.ec/session/901/sub-pay");

    // Mark the session as subscribe=true so GetPaymentSessionUseCase queries subscriptions
    var sessionEntity = sessionRepository.findByMerchantReference("ORDER-SUBSCRIBE-GET-001").orElseThrow();
    sessionEntity.setSubscribe(true);
    sessionRepository.save(sessionEntity);

    wireMockServer.stubFor(
        WireMock.post(urlEqualTo("/api/session/901"))
            .willReturn(
                okJson(
                    """
                    {
                      "requestId": 901,
                      "status": {
                        "status": "APPROVED",
                        "reason": "00",
                        "message": "Approved",
                        "date": "2026-08-19T11:00:00-05:00"
                      },
                      "request": null,
                      "payment": [
                        {
                          "status": {"status": "APPROVED", "reason": "00", "message": "Approved", "date": "2026-08-19T11:00:00-05:00"},
                          "internalReference": 67890,
                          "reference": "ORDER-SUBSCRIBE-GET-001",
                          "paymentMethod": "visa",
                          "paymentMethodName": "Visa",
                          "issuerName": "Banco Pichincha",
                          "franchise": "PS_VS",
                          "authorization": "AUTH999",
                          "receipt": "R009",
                          "refunded": false,
                          "amount": null
                        }
                      ],
                      "subscription": {
                        "status": {
                          "status": "OK",
                          "reason": "00",
                          "message": "Subscription tokenized",
                          "date": "2026-08-19T11:00:00-05:00"
                        },
                        "type": "token",
                        "instrument": [
                          {"keyword": "token", "value": "f1a2b3c4d5e6f7a8b9c0d1e2f3a4b5c6d7e8f9a0b1c2d3e4f5a6b7c8d9e0f1a2", "displayOn": "none"},
                          {"keyword": "subtoken", "value": "1234567890123456", "displayOn": "none"},
                          {"keyword": "franchise", "value": "visa", "displayOn": "none"},
                          {"keyword": "franchiseName", "value": "Visa", "displayOn": "none"},
                          {"keyword": "issuerName", "value": "Banco Pichincha", "displayOn": "none"},
                          {"keyword": "lastDigits", "value": "3456", "displayOn": "none"},
                          {"keyword": "validUntil", "value": "2029-12-31", "displayOn": "none"}
                        ]
                      }
                    }
                    """)));

    mockMvc
        .perform(
            get("/api/v1/payments/sessions/ORDER-SUBSCRIBE-GET-001")
                .with(jwt().jwt(builder -> builder.tokenValue(generateToken()))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.reference").value("ORDER-SUBSCRIBE-GET-001"))
        .andExpect(jsonPath("$.status").value("APPROVED"))
        .andExpect(jsonPath("$.requestId").value(901))
        .andExpect(jsonPath("$.subscriptions").exists())
        .andExpect(jsonPath("$.subscriptions[0].token").value("f1a2b3c4d5e6f7a8b9c0d1e2f3a4b5c6d7e8f9a0b1c2d3e4f5a6b7c8d9e0f1a2"))
        .andExpect(jsonPath("$.subscriptions[0].subtoken").value("1234567890123456"))
        .andExpect(jsonPath("$.subscriptions[0].franchise").value("visa"))
        .andExpect(jsonPath("$.subscriptions[0].lastDigits").value("3456"));

    // Verify subscription was persisted in payment_subscription table
    var subs = subscriptionRepository.findByPaymentSessionId(sessionEntity.getId());
    org.junit.jupiter.api.Assertions.assertEquals(1, subs.size());
    org.junit.jupiter.api.Assertions.assertEquals("f1a2b3c4d5e6f7a8b9c0d1e2f3a4b5c6d7e8f9a0b1c2d3e4f5a6b7c8d9e0f1a2", subs.get(0).getToken());
    org.junit.jupiter.api.Assertions.assertEquals("visa", subs.get(0).getFranchise());
    org.junit.jupiter.api.Assertions.assertEquals("3456", subs.get(0).getLastDigits());

    // Verify session status was updated to APPROVED
    var updated = sessionRepository.findByMerchantReference("ORDER-SUBSCRIBE-GET-001");
    org.junit.jupiter.api.Assertions.assertTrue(updated.isPresent());
    org.junit.jupiter.api.Assertions.assertEquals("APPROVED", updated.get().getStatus());
  }
}
