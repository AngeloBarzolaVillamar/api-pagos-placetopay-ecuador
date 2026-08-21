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
 * Integration test for POST /api/v1/payments/tokens/{token}/invalidate.
 *
 * <p>Uses MockMvc with real Spring context, WireMock for PlacetoPay API stubbing, and
 * Testcontainers PostgreSQL for persistence verification.
 */
@SpringBootTest
@ActiveProfiles("testcontainers")
@DisplayName("InvalidateTokenController — POST /api/v1/payments/tokens/{token}/invalidate")
class InvalidateTokenControllerIntegrationTest {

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
  @Autowired private InMemoryIdempotencyAdapter idempotencyAdapter;

  private MockMvc mockMvc;

  private PaymentSubscriptionEntity insertSubscription(String token) {
    OffsetDateTime now = OffsetDateTime.now();
    UUID sessionId = UUID.randomUUID();

    PaymentSessionEntity session =
        PaymentSessionEntity.builder()
            .id(sessionId)
            .requestId(100L)
            .merchantReference("ORDER-INVALIDATE-" + UUID.randomUUID().toString().substring(0, 8))
            .sessionType("SUBSCRIPTION")
            .status("APPROVED")
            .processUrl("https://checkout-test.placetopay.ec/session/100/abc")
            .description("Test session for invalidation")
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
    autopayRepository.deleteAll();
    subscriptionRepository.deleteAll();
    sessionRepository.deleteAll();
    idempotencyAdapter.clear();
  }

  // --- POST /tokens/{token}/invalidate — success ---

  @Test
  @DisplayName("POST invalidate with valid token returns 200 with APPROVED status")
  void invalidateTokenSuccess() throws Exception {
    String token = "e07ca9986cf0ecac8a557fa11c07bf37ea35e9e3e3a4180c49";
    insertSubscription(token);

    wireMockServer.stubFor(
        WireMock.post(urlEqualTo("/api/instrument/invalidate"))
            .willReturn(
                okJson(
                    """
                    {
                      "status": {"status": "APPROVED", "reason": "00", "message": "The petition has been successfully approved", "date": "2026-08-20T10:00:00-05:00"}
                    }
                    """)));

    mockMvc
        .perform(
            post("/api/v1/payments/tokens/{token}/invalidate", token)
                .with(jwt().jwt(builder -> builder.tokenValue(generateToken())))
                .contentType(MediaType.APPLICATION_JSON))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("APPROVED"))
        .andExpect(jsonPath("$.statusReason").value("00"))
        .andExpect(jsonPath("$.statusMessage").value("The petition has been successfully approved"))
        .andExpect(jsonPath("$.token").value("e07ca9...0c49"));

    var subscription = subscriptionRepository.findByToken(token);
    org.junit.jupiter.api.Assertions.assertTrue(subscription.isPresent());
    org.junit.jupiter.api.Assertions.assertEquals(
        "INVALIDATED", subscription.get().getStatus());

    wireMockServer.verify(1, postRequestedFor(urlEqualTo("/api/instrument/invalidate")));
  }

  // --- POST /tokens/{token}/invalidate — subscription not found ---

  @Test
  @DisplayName("POST invalidate with non-existent token returns 404")
  void invalidateNonExistentTokenReturns404() throws Exception {
    mockMvc
        .perform(
            post("/api/v1/payments/tokens/{token}/invalidate", "nonexistent-token-12345")
                .with(jwt().jwt(builder -> builder.tokenValue(generateToken())))
                .contentType(MediaType.APPLICATION_JSON))
        .andExpect(status().isNotFound())
        .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
        .andExpect(jsonPath("$.title").value("Not Found"))
        .andExpect(jsonPath("$.token").value("nonexistent-token-12345"));
  }

  // --- POST /tokens/{token}/invalidate — gateway error ---

  @Test
  @DisplayName("POST invalidate when PlacetoPay returns FAILED status returns 502")
  void invalidateGatewayRejects() throws Exception {
    String token = "failed-token-abc123";
    insertSubscription(token);

    wireMockServer.stubFor(
        WireMock.post(urlEqualTo("/api/instrument/invalidate"))
            .willReturn(
                okJson(
                    """
                    {
                      "status": {"status": "FAILED", "reason": "XN", "message": "The token used is invalid", "date": "2026-08-20T11:00:00-05:00"}
                    }
                    """)));

    mockMvc
        .perform(
            post("/api/v1/payments/tokens/{token}/invalidate", token)
                .with(jwt().jwt(builder -> builder.tokenValue(generateToken())))
                .contentType(MediaType.APPLICATION_JSON))
        .andExpect(status().isBadGateway())
        .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
        .andExpect(jsonPath("$.title").value("Gateway Error"))
        .andExpect(jsonPath("$.reason").value("XN"));

    wireMockServer.verify(1, postRequestedFor(urlEqualTo("/api/instrument/invalidate")));
  }

  // --- POST /tokens/{token}/invalidate — unauthenticated ---

  @Test
  @DisplayName("POST invalidate without auth token returns 401")
  void invalidateUnauthenticated() throws Exception {
    mockMvc
        .perform(post("/api/v1/payments/tokens/{token}/invalidate", "some-token"))
        .andExpect(status().isUnauthorized())
        .andExpect(content().contentTypeCompatibleWith("application/problem+json"));
  }
}
