package com.placetopay.payments.infrastructure.audit;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.okJson;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.client.WireMock;
import com.placetopay.payments.infrastructure.persistence.ApiAuditLogRepository;
import com.placetopay.payments.infrastructure.persistence.PaymentSessionEntity;
import com.placetopay.payments.infrastructure.persistence.PaymentSessionRepository;
import com.placetopay.payments.infrastructure.persistence.PaymentSubscriptionEntity;
import com.placetopay.payments.infrastructure.persistence.PaymentSubscriptionRepository;
import com.placetopay.payments.infrastructure.persistence.TokenCollectRepository;
import com.placetopay.payments.test.InMemoryIdempotencyAdapter;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.UUID;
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
 * Integration test for {@link AuditInterceptor}.
 *
 * <p>Verifies that every outbound PlacetoPay API call generates an entry in the
 * {@code api_audit_log} table. Uses MockMvc with real Spring context, WireMock for
 * PlacetoPay API stubbing, and Testcontainers PostgreSQL for persistence verification.
 */
@SpringBootTest
@ActiveProfiles("testcontainers")
@DisplayName("AuditInterceptor — api_audit_log persistence")
class AuditInterceptorIntegrationTest {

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
  @Autowired private PaymentSubscriptionRepository subscriptionRepository;
  @Autowired private TokenCollectRepository tokenCollectRepository;
  @Autowired private ApiAuditLogRepository auditLogRepository;
  @Autowired private InMemoryIdempotencyAdapter idempotencyAdapter;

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
    auditLogRepository.deleteAll();
    tokenCollectRepository.deleteAll();
    subscriptionRepository.deleteAll();
    sessionRepository.deleteAll();
    idempotencyAdapter.clear();
  }

  @Test
  @DisplayName("create session generates audit log entry with endpoint and HTTP status")
  void createSessionGeneratesAuditEntry() throws Exception {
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
                      "requestId": 100,
                      "processUrl": "https://checkout-test.placetopay.ec/session/100/abc"
                    }
                    """)));

    String requestBody =
        """
        {
          "reference": "AUDIT-001",
          "currency": "USD",
          "amount": 50.00,
          "description": "Audit test payment",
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
        .andExpect(status().isCreated());

    var auditEntries = auditLogRepository.findAll();
    org.junit.jupiter.api.Assertions.assertEquals(1, auditEntries.size());

    var entry = auditEntries.get(0);
    org.junit.jupiter.api.Assertions.assertEquals("/api/session", entry.getApiEndpoint());
    org.junit.jupiter.api.Assertions.assertEquals("POST", entry.getHttpMethod());
    org.junit.jupiter.api.Assertions.assertEquals(200, entry.getHttpStatus());
    org.junit.jupiter.api.Assertions.assertNotNull(entry.getDurationMs());
    org.junit.jupiter.api.Assertions.assertNotNull(entry.getCorrelationId());
    org.junit.jupiter.api.Assertions.assertNotNull(entry.getCreatedAt());
    org.junit.jupiter.api.Assertions.assertNotNull(entry.getRequestBody());
    org.junit.jupiter.api.Assertions.assertNotNull(entry.getResponseBody());
  }

  @Test
  @DisplayName("tranKey is redacted in the audit request body")
  void tranKeyIsRedactedInAuditLog() throws Exception {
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
                      "requestId": 101,
                      "processUrl": "https://checkout-test.placetopay.ec/session/101/abc"
                    }
                    """)));

    String requestBody =
        """
        {
          "reference": "AUDIT-REDACT",
          "currency": "USD",
          "amount": 25.00,
          "description": "Redaction test",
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
        .andExpect(status().isCreated());

    var auditEntries = auditLogRepository.findAll();
    org.junit.jupiter.api.Assertions.assertEquals(1, auditEntries.size());
    String savedRequestBody = auditEntries.get(0).getRequestBody();
    org.junit.jupiter.api.Assertions.assertNotNull(savedRequestBody);
    org.junit.jupiter.api.Assertions.assertTrue(
        savedRequestBody.contains("[REDACTED]"),
        "tranKey should be redacted in audit log, was: " + savedRequestBody);
    org.junit.jupiter.api.Assertions.assertFalse(
        savedRequestBody.matches("(?s).*\"tranKey\"\\s*:\\s*\"(?!\\[REDACTED\\])[^\"]*\".*"),
        "No raw tranKey values should appear in audit log, was: " + savedRequestBody);
  }

  @Test
  @DisplayName("error response from PlacetoPay still generates audit log entry")
  void errorResponseGeneratesAuditEntry() throws Exception {
    wireMockServer.stubFor(
        WireMock.post(urlEqualTo("/api/session"))
            .willReturn(
                aResponse()
                    .withStatus(400)
                    .withHeader("Content-Type", "application/json")
                    .withBody(
                        """
                        {
                          "status": {
                            "status": "FAILED",
                            "reason": "BR",
                            "message": "Invalid payment amount",
                            "date": "2026-08-18T10:00:00-05:00"
                          }
                        }
                        """)));

    String requestBody =
        """
        {
          "reference": "AUDIT-ERR",
          "currency": "USD",
          "amount": 10.00,
          "description": "Error test",
          "returnUrl": "https://example.com/return",
          "cancelUrl": "https://example.com/cancel",
          "ipAddress": "127.0.0.1",
          "userAgent": "TestAgent/1.0",
          "locale": "es_EC"
        }
        """;

    // PlacetoPayClientException maps to 502 Bad Gateway in GlobalExceptionHandler
    mockMvc
        .perform(
            post("/api/v1/payments/sessions")
                .with(jwt().jwt(builder -> builder.tokenValue(generateToken())))
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestBody))
        .andExpect(status().isBadGateway());

    var auditEntries = auditLogRepository.findAll();
    org.junit.jupiter.api.Assertions.assertEquals(1, auditEntries.size());

    var entry = auditEntries.get(0);
    org.junit.jupiter.api.Assertions.assertEquals("/api/session", entry.getApiEndpoint());
    org.junit.jupiter.api.Assertions.assertEquals("POST", entry.getHttpMethod());
    org.junit.jupiter.api.Assertions.assertEquals(400, entry.getHttpStatus());
  }

  @Test
  @DisplayName("response body is captured in audit log")
  void responseBodyIsCaptured() throws Exception {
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
                      "requestId": 102,
                      "processUrl": "https://checkout-test.placetopay.ec/session/102/abc"
                    }
                    """)));

    String requestBody =
        """
        {
          "reference": "AUDIT-RESP",
          "currency": "USD",
          "amount": 75.00,
          "description": "Response body test",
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
        .andExpect(status().isCreated());

    var auditEntries = auditLogRepository.findAll();
    org.junit.jupiter.api.Assertions.assertEquals(1, auditEntries.size());
    String responseBody = auditEntries.get(0).getResponseBody();
    org.junit.jupiter.api.Assertions.assertNotNull(responseBody);
    org.junit.jupiter.api.Assertions.assertTrue(
        responseBody.contains("requestId"), "response body should contain requestId, was: " + responseBody);
    org.junit.jupiter.api.Assertions.assertTrue(
        responseBody.contains("102"), "response body should contain 102, was: " + responseBody);
    org.junit.jupiter.api.Assertions.assertTrue(
        responseBody.contains("processUrl"), "response body should contain processUrl, was: " + responseBody);
  }

  @Test
  @DisplayName("multiple API calls generate separate audit entries with unique correlation IDs")
  void multipleCallsGenerateSeparateEntries() throws Exception {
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
                      "requestId": 200,
                      "processUrl": "https://checkout-test.placetopay.ec/session/200/abc"
                    }
                    """)));

    for (int i = 0; i < 3; i++) {
      String requestBody =
          """
          {
            "reference": "AUDIT-MULTI-%d",
            "currency": "USD",
            "amount": 10.00,
            "description": "Multi call test",
            "returnUrl": "https://example.com/return",
            "cancelUrl": "https://example.com/cancel",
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
                  .content(requestBody))
          .andExpect(status().isCreated());

      sessionRepository.deleteAll();
    }

    var auditEntries = auditLogRepository.findAll();
    org.junit.jupiter.api.Assertions.assertEquals(3, auditEntries.size());

    long uniqueCorrelationIds =
        auditEntries.stream().map(e -> e.getCorrelationId()).distinct().count();
    org.junit.jupiter.api.Assertions.assertEquals(3, uniqueCorrelationIds);
  }

  @Test
  @DisplayName("audit entry has UUID id and timestamps")
  void auditEntryHasUuidAndTimestamps() throws Exception {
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
                      "requestId": 300,
                      "processUrl": "https://checkout-test.placetopay.ec/session/300/abc"
                    }
                    """)));

    String requestBody =
        """
        {
          "reference": "AUDIT-UUID",
          "currency": "USD",
          "amount": 15.00,
          "description": "UUID test",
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
        .andExpect(status().isCreated());

    var auditEntries = auditLogRepository.findAll();
    org.junit.jupiter.api.Assertions.assertEquals(1, auditEntries.size());
    var entry = auditEntries.get(0);
    org.junit.jupiter.api.Assertions.assertNotNull(entry.getId());
    org.junit.jupiter.api.Assertions.assertNotNull(entry.getCreatedAt());
  }

  @Test
  @DisplayName("subscription token is redacted in the audit request body for collect calls")
  void tokenIsRedactedInAuditLogForCollect() throws Exception {
    String token = "e07ca9986cf0ecac8a557fa11c07bf37ea35e9e3e3a4180c49";
    insertSubscription(token);

    wireMockServer.stubFor(
        WireMock.post(urlEqualTo("/api/collect"))
            .willReturn(
                okJson(
                    """
                    {
                      "requestId": 500,
                      "status": {"status": "APPROVED", "reason": "00", "message": "Approved", "date": "2026-08-20T10:00:00-05:00"},
                      "request": {},
                      "payment": [
                        {
                          "status": {"status": "APPROVED", "reason": "00", "message": "Approved", "date": "2026-08-20T10:00:00-05:00"},
                          "internalReference": 50001,
                          "reference": "AUDIT-TOKEN-REDACT",
                          "paymentMethod": "visa",
                          "paymentMethodName": "Visa",
                          "issuerName": "Test Bank",
                          "franchise": "PS_VS",
                          "authorization": "AUTH-500",
                          "receipt": "R-500",
                          "refunded": false,
                          "amount": {
                            "from": {"currency": "USD", "total": 50.00},
                            "to": {"currency": "USD", "total": 50.00},
                            "factor": 1
                          }
                        }
                      ],
                      "subscription": null
                    }
                    """)));

    String requestBody =
        """
        {
          "token": "%s",
          "reference": "AUDIT-TOKEN-REDACT",
          "description": "Token redaction test",
          "currency": "USD",
          "amount": 50.00,
          "ipAddress": "127.0.0.1",
          "userAgent": "TestAgent/1.0",
          "locale": "es_EC"
        }
        """.formatted(token);

    mockMvc
        .perform(
            post("/api/v1/payments/collect")
                .with(jwt().jwt(builder -> builder.tokenValue(generateToken())))
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestBody))
        .andExpect(status().isCreated());

    var auditEntries = auditLogRepository.findAll();
    org.junit.jupiter.api.Assertions.assertEquals(1, auditEntries.size());
    String savedRequestBody = auditEntries.get(0).getRequestBody();
    org.junit.jupiter.api.Assertions.assertNotNull(savedRequestBody);
    org.junit.jupiter.api.Assertions.assertTrue(
        savedRequestBody.contains("[REDACTED]"),
        "token should be redacted in audit log, was: " + savedRequestBody);
    org.junit.jupiter.api.Assertions.assertFalse(
        savedRequestBody.contains(token),
        "raw token value must not appear in audit log, was: " + savedRequestBody);
  }

  /**
   * Inserts a session and a subscription entity into the DB for collect-based audit tests.
   *
   * @param token the subscription token to use
   */
  private void insertSubscription(String token) {
    OffsetDateTime now = OffsetDateTime.now();
    UUID sessionId = UUID.randomUUID();

    PaymentSessionEntity session =
        PaymentSessionEntity.builder()
            .id(sessionId)
            .requestId(500L)
            .merchantReference("AUDIT-COLLECT-" + UUID.randomUUID().toString().substring(0, 8))
            .sessionType("SUBSCRIPTION")
            .status("APPROVED")
            .processUrl("https://checkout-test.placetopay.ec/session/500/abc")
            .description("Test session for audit collect test")
            .currency("USD")
            .amountTotal(new BigDecimal("100.00"))
            .allowPartial(false)
            .subscribe(true)
            .returnUrl("https://example.com/return")
            .ipAddress("127.0.0.1")
            .userAgent("TestAgent/1.0")
            .expirationAt(now.plusMinutes(15))
            .rawRequest("{}")
            .createdAt(now)
            .updatedAt(now)
            .build();
    sessionRepository.save(session);

    PaymentSubscriptionEntity subscription =
        PaymentSubscriptionEntity.builder()
            .id(UUID.randomUUID())
            .paymentSessionId(sessionId)
            .status("APPROVED")
            .statusReason("00")
            .statusMessage("Subscription approved")
            .statusDate(now)
            .type("tokenization")
            .token(token)
            .subtoken("sub_" + token.substring(0, Math.min(10, token.length())))
            .franchise("PS_VS")
            .franchiseName("Visa")
            .issuerName("Test Bank")
            .lastDigits("4242")
            .validUntil(now.toLocalDate().plusYears(2))
            .installments(0)
            .instrumentData("{}")
            .createdAt(now)
            .build();
    subscriptionRepository.save(subscription);
  }
}
