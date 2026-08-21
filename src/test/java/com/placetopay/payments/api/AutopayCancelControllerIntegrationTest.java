package com.placetopay.payments.api;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.okJson;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.client.WireMock;
import com.placetopay.payments.infrastructure.persistence.PaymentAutopayEntity;
import com.placetopay.payments.infrastructure.persistence.PaymentAutopayRepository;
import com.placetopay.payments.infrastructure.persistence.PaymentSessionEntity;
import com.placetopay.payments.infrastructure.persistence.PaymentSessionRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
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
 * Integration test for POST /api/v1/payments/autopays/{reference}/cancel.
 *
 * <p>Uses MockMvc with real Spring context, WireMock for PlacetoPay AutoPay API stubbing,
 * and Testcontainers PostgreSQL for persistence verification.
 */
@SpringBootTest
@ActiveProfiles("testcontainers")
@DisplayName("AutopayCancelController — POST /api/v1/payments/autopays/{reference}/cancel")
class AutopayCancelControllerIntegrationTest {

  private static WireMockServer wireMockServer;

  @DynamicPropertySource
  static void configureWireMock(DynamicPropertyRegistry registry) {
    wireMockServer = new WireMockServer();
    wireMockServer.start();
    registry.add("placetopay.autopay-base-url", () -> wireMockServer.baseUrl());
  }

  @Autowired private WebApplicationContext webApplicationContext;
  @Autowired private FilterChainProxy springSecurityFilterChain;
  @Autowired private JwtEncoder jwtEncoder;
  @Autowired private PaymentSessionRepository sessionRepository;
  @Autowired private PaymentAutopayRepository autopayRepository;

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
    autopayRepository.deleteAll();
    sessionRepository.deleteAll();
  }

  private PaymentSessionEntity createSession(String reference) {
    UUID sessionId = UUID.randomUUID();
    OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
    return sessionRepository.save(
        PaymentSessionEntity.builder()
            .id(sessionId)
            .merchantReference(reference)
            .sessionType("AUTOPAY")
            .status("PENDING")
            .currency("USD")
            .amountTotal(new BigDecimal("100.00"))
            .allowPartial(false)
            .subscribe(false)
            .returnUrl("https://merchant.test/return")
            .ipAddress("127.0.0.1")
            .userAgent("TestAgent/1.0")
            .skipResult(false)
            .noBuyerFill(false)
            .expirationAt(now.plusDays(1))
            .rawRequest("{}")
            .createdAt(now)
            .updatedAt(now)
            .build());
  }

  private PaymentAutopayEntity createAutopay(
      UUID sessionId,
      String reference,
      String status,
      String autopayId,
      OffsetDateTime createdAt) {
    return autopayRepository.save(
        PaymentAutopayEntity.builder()
            .id(UUID.randomUUID())
            .paymentSessionId(sessionId)
            .autopayId(autopayId)
            .status(status)
            .reference(reference)
            .description("Test autopay " + reference)
            .action("CREATE")
            .recurringType("FIXED")
            .periodicity("M")
            .interval(1)
            .currency("USD")
            .amountTotal(new BigDecimal("100.00"))
            .createdAt(createdAt)
            .build());
  }

  @Test
  @DisplayName("cancels APPROVED autopay via PlacetoPay API, updates BD to CANCELLED, returns 200")
  void cancelApprovedAutopaySuccess() throws Exception {
    wireMockServer.stubFor(
        WireMock.post(urlEqualTo("/autopay/cancel"))
            .willReturn(
                okJson(
                    """
                    {
                      "status": {
                        "status": "OK",
                        "reason": "00",
                        "message": "The request has been processed successfully",
                        "date": "2026-08-21T12:00:00-05:00"
                      },
                      "id": "ac1cc9ce-83fe-42d7-9708-f6dd5461c89e"
                    }
                    """)));

    PaymentSessionEntity session = createSession("SESSION-CANCEL-001");
    createAutopay(
        session.getId(),
        "AUTOPAY-CANCEL-001",
        "APPROVED",
        "ac1cc9ce-83fe-42d7-9708-f6dd5461c89e",
        OffsetDateTime.now(ZoneOffset.UTC));

    mockMvc
        .perform(
            post("/api/v1/payments/autopays/AUTOPAY-CANCEL-001/cancel")
                .with(jwt().jwt(builder -> builder.tokenValue(generateToken())))
                .contentType(MediaType.APPLICATION_JSON))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.reference").value("AUTOPAY-CANCEL-001"))
        .andExpect(jsonPath("$.status").value("CANCELLED"))
        .andExpect(jsonPath("$.autopayId").value("ac1cc9ce-83fe-42d7-9708-f6dd5461c89e"))
        .andExpect(jsonPath("$.cancelReason").value("00"))
        .andExpect(jsonPath("$.id").exists());

    var savedAutopays = autopayRepository.findByReference("AUTOPAY-CANCEL-001");
    org.junit.jupiter.api.Assertions.assertEquals(1, savedAutopays.size());
    var saved = savedAutopays.get(0);
    org.junit.jupiter.api.Assertions.assertEquals("CANCELLED", saved.getStatus());
    org.junit.jupiter.api.Assertions.assertEquals("00", saved.getStatusReason());

    wireMockServer.verify(1, postRequestedFor(urlEqualTo("/autopay/cancel")));
  }

  @Test
  @DisplayName("cancels PENDING autopay with autopayId, updates BD to CANCELLED, returns 200")
  void cancelPendingAutopaySuccess() throws Exception {
    wireMockServer.stubFor(
        WireMock.post(urlEqualTo("/autopay/cancel"))
            .willReturn(
                okJson(
                    """
                    {
                      "status": {
                        "status": "OK",
                        "reason": "00",
                        "message": "The request has been processed successfully",
                        "date": "2026-08-21T12:00:00-05:00"
                      },
                      "id": "b2dd9ce-83fe-42d7-9708-f6dd5461c89f"
                    }
                    """)));

    PaymentSessionEntity session = createSession("SESSION-CANCEL-002");
    createAutopay(
        session.getId(),
        "AUTOPAY-CANCEL-002",
        "PENDING",
        "b2dd9ce-83fe-42d7-9708-f6dd5461c89f",
        OffsetDateTime.now(ZoneOffset.UTC));

    mockMvc
        .perform(
            post("/api/v1/payments/autopays/AUTOPAY-CANCEL-002/cancel")
                .with(jwt().jwt(builder -> builder.tokenValue(generateToken())))
                .contentType(MediaType.APPLICATION_JSON))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("CANCELLED"))
        .andExpect(jsonPath("$.reference").value("AUTOPAY-CANCEL-002"));

    var savedAutopays = autopayRepository.findByReference("AUTOPAY-CANCEL-002");
    org.junit.jupiter.api.Assertions.assertEquals("CANCELLED", savedAutopays.get(0).getStatus());
  }

  @Test
  @DisplayName("returns 404 when autopay reference does not exist")
  void cancelAutopayNotFound() throws Exception {
    mockMvc
        .perform(
            post("/api/v1/payments/autopays/NONEXISTENT-REF/cancel")
                .with(jwt().jwt(builder -> builder.tokenValue(generateToken())))
                .contentType(MediaType.APPLICATION_JSON))
        .andExpect(status().isNotFound())
        .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
        .andExpect(jsonPath("$.title").value("Not Found"))
        .andExpect(jsonPath("$.reference").value("NONEXISTENT-REF"));
  }

  @Test
  @DisplayName("returns 409 when autopay is already CANCELLED")
  void cancelAlreadyCancelledAutopay() throws Exception {
    PaymentSessionEntity session = createSession("SESSION-CANCEL-003");
    createAutopay(
        session.getId(),
        "AUTOPAY-CANCEL-003",
        "CANCELLED",
        "c3ee9ce-83fe-42d7-9708-f6dd5461c890",
        OffsetDateTime.now(ZoneOffset.UTC));

    mockMvc
        .perform(
            post("/api/v1/payments/autopays/AUTOPAY-CANCEL-003/cancel")
                .with(jwt().jwt(builder -> builder.tokenValue(generateToken())))
                .contentType(MediaType.APPLICATION_JSON))
        .andExpect(status().isConflict())
        .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
        .andExpect(jsonPath("$.title").value("Conflict"))
        .andExpect(jsonPath("$.reference").value("AUTOPAY-CANCEL-003"))
        .andExpect(jsonPath("$.currentStatus").value("CANCELLED"));

    wireMockServer.verify(0, postRequestedFor(urlEqualTo("/autopay/cancel")));
  }

  @Test
  @DisplayName("returns 409 when autopay is FAILED (terminal status)")
  void cancelFailedAutopay() throws Exception {
    PaymentSessionEntity session = createSession("SESSION-CANCEL-004");
    createAutopay(
        session.getId(),
        "AUTOPAY-CANCEL-004",
        "FAILED",
        "d4ff9ce-83fe-42d7-9708-f6dd5461c891",
        OffsetDateTime.now(ZoneOffset.UTC));

    mockMvc
        .perform(
            post("/api/v1/payments/autopays/AUTOPAY-CANCEL-004/cancel")
                .with(jwt().jwt(builder -> builder.tokenValue(generateToken())))
                .contentType(MediaType.APPLICATION_JSON))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.title").value("Conflict"))
        .andExpect(jsonPath("$.currentStatus").value("FAILED"));
  }

  @Test
  @DisplayName("returns 502 when PlacetoPay returns FAILED status")
  void cancelAutopayGatewayRejects() throws Exception {
    wireMockServer.stubFor(
        WireMock.post(urlEqualTo("/autopay/cancel"))
            .willReturn(
                okJson(
                    """
                    {
                      "status": {
                        "status": "FAILED",
                        "reason": "100",
                        "message": "Autopay not found in PlacetoPay",
                        "date": "2026-08-21T12:00:00-05:00"
                      },
                      "id": null
                    }
                    """)));

    PaymentSessionEntity session = createSession("SESSION-CANCEL-005");
    createAutopay(
        session.getId(),
        "AUTOPAY-CANCEL-005",
        "APPROVED",
        "e5ff9ce-83fe-42d7-9708-f6dd5461c892",
        OffsetDateTime.now(ZoneOffset.UTC));

    mockMvc
        .perform(
            post("/api/v1/payments/autopays/AUTOPAY-CANCEL-005/cancel")
                .with(jwt().jwt(builder -> builder.tokenValue(generateToken())))
                .contentType(MediaType.APPLICATION_JSON))
        .andExpect(status().isBadGateway())
        .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
        .andExpect(jsonPath("$.title").value("Gateway Error"));

    var savedAutopays = autopayRepository.findByReference("AUTOPAY-CANCEL-005");
    org.junit.jupiter.api.Assertions.assertEquals("APPROVED", savedAutopays.get(0).getStatus());
  }

  @Test
  @DisplayName("returns 502 when PlacetoPay returns 400 error")
  void cancelAutopayGateway400() throws Exception {
    wireMockServer.stubFor(
        WireMock.post(urlEqualTo("/autopay/cancel"))
            .willReturn(
                aResponse()
                    .withStatus(400)
                    .withHeader("Content-Type", "application/json")
                    .withBody(
                        "{\"status\":{\"status\":\"FAILED\",\"reason\":\"100\",\"message\":\"Bad"
                            + " request\"}}")));

    PaymentSessionEntity session = createSession("SESSION-CANCEL-006");
    createAutopay(
        session.getId(),
        "AUTOPAY-CANCEL-006",
        "APPROVED",
        "f6ff9ce-83fe-42d7-9708-f6dd5461c893",
        OffsetDateTime.now(ZoneOffset.UTC));

    mockMvc
        .perform(
            post("/api/v1/payments/autopays/AUTOPAY-CANCEL-006/cancel")
                .with(jwt().jwt(builder -> builder.tokenValue(generateToken())))
                .contentType(MediaType.APPLICATION_JSON))
        .andExpect(status().isBadGateway())
        .andExpect(jsonPath("$.title").value("Gateway Error"));
  }

  @Test
  @DisplayName("returns 409 when autopay has no PlacetoPay autopayId (not yet authorized)")
  void cancelAutopayWithoutAutopayId() throws Exception {
    PaymentSessionEntity session = createSession("SESSION-CANCEL-007");
    createAutopay(
        session.getId(),
        "AUTOPAY-CANCEL-007",
        "PENDING",
        null,
        OffsetDateTime.now(ZoneOffset.UTC));

    mockMvc
        .perform(
            post("/api/v1/payments/autopays/AUTOPAY-CANCEL-007/cancel")
                .with(jwt().jwt(builder -> builder.tokenValue(generateToken())))
                .contentType(MediaType.APPLICATION_JSON))
        .andExpect(status().isConflict())
        .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
        .andExpect(jsonPath("$.title").value("Conflict"))
        .andExpect(jsonPath("$.reference").value("AUTOPAY-CANCEL-007"))
        .andExpect(jsonPath("$.currentStatus").value("PENDING"));

    wireMockServer.verify(0, postRequestedFor(urlEqualTo("/autopay/cancel")));
  }

  @Test
  @DisplayName("returns 401 when no auth token is provided")
  void cancelAutopayUnauthenticated() throws Exception {
    mockMvc
        .perform(
            post("/api/v1/payments/autopays/SOME-REF/cancel")
                .contentType(MediaType.APPLICATION_JSON))
        .andExpect(status().isUnauthorized())
        .andExpect(content().contentTypeCompatibleWith("application/problem+json"));
  }
}
