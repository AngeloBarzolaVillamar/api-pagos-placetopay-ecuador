package com.placetopay.payments.api;

import static com.github.tomakehurst.wiremock.client.WireMock.okJson;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.client.WireMock;
import com.placetopay.payments.infrastructure.persistence.PaymentAutopayRepository;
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
 * Integration test for POST /api/v1/payments/collect.
 *
 * <p>Uses MockMvc with real Spring context, WireMock for PlacetoPay API stubbing, and
 * Testcontainers PostgreSQL for persistence verification.
 */
@SpringBootTest
@ActiveProfiles("testcontainers")
@DisplayName("CollectWithTokenController — POST /api/v1/payments/collect")
class CollectWithTokenControllerIntegrationTest {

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
  @Autowired private PaymentSubscriptionRepository subscriptionRepository;
  @Autowired private TokenCollectRepository tokenCollectRepository;
  @Autowired private InMemoryIdempotencyAdapter idempotencyAdapter;

  private MockMvc mockMvc;

  /**
   * Inserts a session and a subscription entity into the DB for collect tests.
   *
   * @param token the subscription token to use
   * @return the persisted subscription entity
   */
  private PaymentSubscriptionEntity insertSubscription(String token) {
    OffsetDateTime now = OffsetDateTime.now();
    UUID sessionId = UUID.randomUUID();

    PaymentSessionEntity session =
        PaymentSessionEntity.builder()
            .id(sessionId)
            .requestId(100L)
            .merchantReference("ORDER-COLLECT-" + UUID.randomUUID().toString().substring(0, 8))
            .sessionType("SUBSCRIPTION")
            .status("APPROVED")
            .processUrl("https://checkout-test.placetopay.ec/session/100/abc")
            .description("Test session for collect")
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
    return subscriptionRepository.save(subscription);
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
    tokenCollectRepository.deleteAll();
    autopayRepository.deleteAll();
    subscriptionRepository.deleteAll();
    sessionRepository.deleteAll();
    idempotencyAdapter.clear();
  }

  // --- POST /api/v1/payments/collect — success ---

  @Test
  @DisplayName("POST collect with valid token returns 201 with APPROVED status")
  void collectWithTokenSuccess() throws Exception {
    String token = "e07ca9986cf0ecac8a557fa11c07bf37ea35e9e3e3a4180c49";
    insertSubscription(token);

    wireMockServer.stubFor(
        WireMock.post(urlEqualTo("/api/collect"))
            .willReturn(
                okJson(
                    """
                    {
                      "requestId": 200,
                      "status": {"status": "APPROVED", "reason": "00", "message": "The request has been successfully approved", "date": "2026-08-20T10:00:00-05:00"},
                      "request": {},
                      "payment": [
                        {
                          "status": {"status": "APPROVED", "reason": "00", "message": "Approved", "date": "2026-08-20T10:00:00-05:00"},
                          "internalReference": 12345,
                          "reference": "COLLECT-001",
                          "paymentMethod": "visa",
                          "paymentMethodName": "Visa",
                          "issuerName": "Test Bank",
                          "franchise": "PS_VS",
                          "authorization": "AUTH-COLLECT-001",
                          "receipt": "R-COLLECT-001",
                          "refunded": false,
                          "amount": {
                            "from": {"currency": "USD", "total": 100.00},
                            "to": {"currency": "USD", "total": 100.00},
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
          "reference": "COLLECT-001",
          "description": "Monthly subscription charge",
          "currency": "USD",
          "amount": 100.00,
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
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.reference").value("COLLECT-001"))
        .andExpect(jsonPath("$.status").value("APPROVED"))
        .andExpect(jsonPath("$.internalReference").value(12345))
        .andExpect(jsonPath("$.authorization").value("AUTH-COLLECT-001"))
        .andExpect(jsonPath("$.currency").value("USD"))
        .andExpect(jsonPath("$.amount").value(100.00))
        .andExpect(jsonPath("$.franchise").value("PS_VS"))
        .andExpect(jsonPath("$.paymentMethod").value("visa"));

    var collects = tokenCollectRepository.findByReference("COLLECT-001");
    org.junit.jupiter.api.Assertions.assertEquals(1, collects.size());
    org.junit.jupiter.api.Assertions.assertEquals("APPROVED", collects.get(0).getStatus());
    org.junit.jupiter.api.Assertions.assertEquals(12345L, collects.get(0).getInternalReference());

    wireMockServer.verify(1, postRequestedFor(urlEqualTo("/api/collect")));
  }

  // --- POST /api/v1/payments/collect — subscription not found ---

  @Test
  @DisplayName("POST collect with non-existent token returns 404")
  void collectWithNonExistentTokenReturns404() throws Exception {
    String requestBody =
        """
        {
          "token": "nonexistent-token-12345",
          "reference": "COLLECT-404",
          "description": "Test",
          "currency": "USD",
          "amount": 50.00,
          "ipAddress": "127.0.0.1",
          "userAgent": "TestAgent/1.0"
        }
        """;

    mockMvc
        .perform(
            post("/api/v1/payments/collect")
                .with(jwt().jwt(builder -> builder.tokenValue(generateToken())))
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestBody))
        .andExpect(status().isNotFound())
        .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
        .andExpect(jsonPath("$.title").value("Not Found"))
        .andExpect(jsonPath("$.token").value("nonexistent-token-12345"));
  }

  // --- POST /api/v1/payments/collect — validation errors ---

  @Test
  @DisplayName("POST collect without token returns 400")
  void collectWithoutTokenReturns400() throws Exception {
    String requestBody =
        """
        {
          "reference": "COLLECT-NO-TOKEN",
          "currency": "USD",
          "amount": 100.00,
          "ipAddress": "127.0.0.1",
          "userAgent": "TestAgent/1.0"
        }
        """;

    mockMvc
        .perform(
            post("/api/v1/payments/collect")
                .with(jwt().jwt(builder -> builder.tokenValue(generateToken())))
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestBody))
        .andExpect(status().isBadRequest())
        .andExpect(content().contentTypeCompatibleWith("application/problem+json"));
  }

  @Test
  @DisplayName("POST collect with negative amount returns 400")
  void collectWithNegativeAmountReturns400() throws Exception {
    String requestBody =
        """
        {
          "token": "some-token",
          "reference": "COLLECT-NEG",
          "currency": "USD",
          "amount": -50.00,
          "ipAddress": "127.0.0.1",
          "userAgent": "TestAgent/1.0"
        }
        """;

    mockMvc
        .perform(
            post("/api/v1/payments/collect")
                .with(jwt().jwt(builder -> builder.tokenValue(generateToken())))
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestBody))
        .andExpect(status().isBadRequest())
        .andExpect(content().contentTypeCompatibleWith("application/problem+json"));
  }

  @Test
  @DisplayName("POST collect without ipAddress returns 400")
  void collectWithoutIpAddressReturns400() throws Exception {
    String requestBody =
        """
        {
          "token": "some-token",
          "reference": "COLLECT-NO-IP",
          "currency": "USD",
          "amount": 100.00,
          "userAgent": "TestAgent/1.0"
        }
        """;

    mockMvc
        .perform(
            post("/api/v1/payments/collect")
                .with(jwt().jwt(builder -> builder.tokenValue(generateToken())))
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestBody))
        .andExpect(status().isBadRequest())
        .andExpect(content().contentTypeCompatibleWith("application/problem+json"));
  }

  // --- POST /api/v1/payments/collect — gateway error ---

  @Test
  @DisplayName("POST collect when PlacetoPay returns FAILED status returns 502")
  void collectGatewayRejects() throws Exception {
    String token = "failed-token-abc123";
    insertSubscription(token);

    wireMockServer.stubFor(
        WireMock.post(urlEqualTo("/api/collect"))
            .willReturn(
                okJson(
                    """
                    {
                      "requestId": 201,
                      "status": {"status": "FAILED", "reason": "invalid_token", "message": "The token is no longer valid", "date": "2026-08-20T11:00:00-05:00"},
                      "request": {},
                      "payment": [],
                      "subscription": null
                    }
                    """)));

    String requestBody =
        """
        {
          "token": "%s",
          "reference": "COLLECT-FAIL",
          "description": "Test failed collect",
          "currency": "USD",
          "amount": 100.00,
          "ipAddress": "127.0.0.1",
          "userAgent": "TestAgent/1.0"
        }
        """.formatted(token);

    mockMvc
        .perform(
            post("/api/v1/payments/collect")
                .with(jwt().jwt(builder -> builder.tokenValue(generateToken())))
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestBody))
        .andExpect(status().isBadGateway())
        .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
        .andExpect(jsonPath("$.title").value("Gateway Error"))
        .andExpect(jsonPath("$.reason").value("invalid_token"));

    wireMockServer.verify(1, postRequestedFor(urlEqualTo("/api/collect")));
  }

  // --- POST /api/v1/payments/collect — unauthenticated ---

  @Test
  @DisplayName("POST collect without auth token returns 401")
  void collectUnauthenticated() throws Exception {
    mockMvc
        .perform(post("/api/v1/payments/collect"))
        .andExpect(status().isUnauthorized())
        .andExpect(content().contentTypeCompatibleWith("application/problem+json"));
  }
}
