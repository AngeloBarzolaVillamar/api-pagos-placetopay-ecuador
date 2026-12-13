package com.placetopay.payments.api;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.okJson;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.client.WireMock;
import com.placetopay.payments.infrastructure.persistence.PaymentAutopayRepository;
import com.placetopay.payments.infrastructure.persistence.PaymentSessionRepository;
import com.placetopay.payments.test.InMemoryIdempotencyAdapter;
import java.time.Instant;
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
 * Integration test for POST /api/v1/payments/autopays/sessions.
 *
 * <p>Uses MockMvc with real Spring context, WireMock for PlacetoPay AutoPay API stubbing,
 * and Testcontainers PostgreSQL for persistence verification.
 */
@SpringBootTest
@ActiveProfiles("testcontainers")
@DisplayName("AutopaySessionController — POST /api/v1/payments/autopays/sessions")
class AutopaySessionControllerIntegrationTest {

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
    autopayRepository.deleteAll();
    sessionRepository.deleteAll();
    idempotencyAdapter.clear();
  }

  @Test
  @DisplayName(
      "creates autopay session with FIXED recurring, persists session + autopay, returns 201")
  void createAutopaySessionFixedSuccess() throws Exception {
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
                        "date": "2026-08-21T10:00:00-05:00"
                      },
                      "requestId": 500,
                      "processUrl": "https://checkout-test.placetopay.ec/session/500/autopay123"
                    }
                    """)));

    String requestBody =
        """
        {
          "reference": "AUTOPAY-IT-001",
          "description": "Fixed amount autopay subscription",
          "action": "CREATE",
          "recurring": {
            "type": "FIXED",
            "periodicity": "M",
            "interval": 1,
            "maxPeriods": 12,
            "startDate": "2026-12-01",
            "nextPayment": "2026-12-05",
            "dueDate": "2027-11-26",
            "notificationUrl": "https://merchant.test/notification"
          },
          "currency": "USD",
          "amount": 100.00,
          "returnUrl": "https://merchant.test/return",
          "cancelUrl": "https://merchant.test/cancel",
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
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.id").exists())
        .andExpect(jsonPath("$.requestId").value(500))
        .andExpect(jsonPath("$.reference").value("AUTOPAY-IT-001"))
        .andExpect(jsonPath("$.status").value("PENDING"))
        .andExpect(
            jsonPath("$.processUrl")
                .value("https://checkout-test.placetopay.ec/session/500/autopay123"))
        .andExpect(header().exists("Location"));

    var savedSession = sessionRepository.findByMerchantReference("AUTOPAY-IT-001");
    org.junit.jupiter.api.Assertions.assertTrue(savedSession.isPresent());
    org.junit.jupiter.api.Assertions.assertEquals(500L, savedSession.get().getRequestId());
    org.junit.jupiter.api.Assertions.assertEquals("AUTOPAY", savedSession.get().getSessionType());

    var savedAutopays = autopayRepository.findByReference("AUTOPAY-IT-001");
    org.junit.jupiter.api.Assertions.assertEquals(1, savedAutopays.size());
    var savedAutopay = savedAutopays.get(0);
    org.junit.jupiter.api.Assertions.assertEquals("PENDING", savedAutopay.getStatus());
    org.junit.jupiter.api.Assertions.assertEquals("CREATE", savedAutopay.getAction());
    org.junit.jupiter.api.Assertions.assertEquals("FIXED", savedAutopay.getRecurringType());
    org.junit.jupiter.api.Assertions.assertEquals("M", savedAutopay.getPeriodicity());
    org.junit.jupiter.api.Assertions.assertEquals(12, savedAutopay.getMaxPeriods());
  }

  @Test
  @DisplayName("creates autopay session with TOTAL_BALANCE recurring, persists, returns 201")
  void createAutopaySessionTotalBalanceSuccess() throws Exception {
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
                        "date": "2026-08-21T10:00:00-05:00"
                      },
                      "requestId": 501,
                      "processUrl": "https://checkout-test.placetopay.ec/session/501/autopay456"
                    }
                    """)));

    String requestBody =
        """
        {
          "reference": "AUTOPAY-IT-002",
          "description": "Total balance autopay",
          "action": "CREATE",
          "dueDay": "15",
          "recurring": {
            "type": "TOTAL_BALANCE",
            "periodicity": "M",
            "interval": 1,
            "startDate": "2026-12-01",
            "notificationUrl": "https://merchant.test/notification"
          },
          "currency": "USD",
          "amount": 250.00,
          "returnUrl": "https://merchant.test/return",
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
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.requestId").value(501))
        .andExpect(jsonPath("$.reference").value("AUTOPAY-IT-002"))
        .andExpect(jsonPath("$.status").value("PENDING"));

    var savedAutopays = autopayRepository.findByReference("AUTOPAY-IT-002");
    org.junit.jupiter.api.Assertions.assertEquals(1, savedAutopays.size());
    org.junit.jupiter.api.Assertions.assertEquals(
        "TOTAL_BALANCE", savedAutopays.get(0).getRecurringType());
    org.junit.jupiter.api.Assertions.assertEquals(15, savedAutopays.get(0).getDueDay());
  }

  @Test
  @DisplayName("creates autopay session with MINIMUM_BALANCE recurring, persists, returns 201")
  void createAutopaySessionMinimumBalanceSuccess() throws Exception {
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
                        "date": "2026-08-21T10:00:00-05:00"
                      },
                      "requestId": 502,
                      "processUrl": "https://checkout-test.placetopay.ec/session/502/autopay789"
                    }
                    """)));

    String requestBody =
        """
        {
          "reference": "AUTOPAY-IT-003",
          "description": "Minimum balance autopay",
          "action": "CREATE",
          "recurring": {
            "type": "MINIMUM_BALANCE",
            "periodicity": "W",
            "interval": 2,
            "startDate": "2026-12-01",
            "notificationUrl": "https://merchant.test/notification"
          },
          "currency": "USD",
          "amount": 50.00,
          "returnUrl": "https://merchant.test/return",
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
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.requestId").value(502))
        .andExpect(jsonPath("$.reference").value("AUTOPAY-IT-003"));

    var savedAutopays = autopayRepository.findByReference("AUTOPAY-IT-003");
    org.junit.jupiter.api.Assertions.assertEquals(1, savedAutopays.size());
    org.junit.jupiter.api.Assertions.assertEquals(
        "MINIMUM_BALANCE", savedAutopays.get(0).getRecurringType());
    org.junit.jupiter.api.Assertions.assertEquals("W", savedAutopays.get(0).getPeriodicity());
    org.junit.jupiter.api.Assertions.assertEquals(2, savedAutopays.get(0).getInterval());
  }

  @Test
  @DisplayName("returns 400 when required fields are missing")
  void createAutopaySessionValidationFails() throws Exception {
    String requestBody = "{\"reference\":\"\", \"action\":\"CREATE\"}";

    mockMvc
        .perform(
            post("/api/v1/payments/autopays/sessions")
                .with(jwt().jwt(builder -> builder.tokenValue(generateToken())))
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestBody))
        .andExpect(status().isBadRequest())
        .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
        .andExpect(jsonPath("$.title").value("Validation Error"))
        .andExpect(jsonPath("$.fieldErrors").exists());
  }

  @Test
  @DisplayName("returns 400 when recurring.type is invalid")
  void createAutopaySessionInvalidRecurringType() throws Exception {
    String requestBody =
        """
        {
          "reference": "AUTOPAY-IT-INVALID",
          "action": "CREATE",
          "recurring": {
            "type": "INVALID",
            "periodicity": "M",
            "interval": 1,
            "startDate": "2026-12-01"
          },
          "currency": "USD",
          "amount": 100.00,
          "returnUrl": "https://merchant.test/return",
          "ipAddress": "127.0.0.1",
          "userAgent": "TestAgent/1.0"
        }
        """;

    mockMvc
        .perform(
            post("/api/v1/payments/autopays/sessions")
                .with(jwt().jwt(builder -> builder.tokenValue(generateToken())))
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestBody))
        .andExpect(status().isBadRequest())
        .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
        .andExpect(jsonPath("$.title").value("Validation Error"));
  }

  @Test
  @DisplayName("returns 401 when no auth token is provided")
  void createAutopaySessionUnauthenticated() throws Exception {
    mockMvc
        .perform(
            post("/api/v1/payments/autopays/sessions")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"reference\":\"AUTOPAY-001\"}"))
        .andExpect(status().isUnauthorized())
        .andExpect(content().contentTypeCompatibleWith("application/problem+json"));
  }

  @Test
  @DisplayName("returns 502 when PlacetoPay returns FAILED status")
  void createAutopaySessionGatewayRejects() throws Exception {
    wireMockServer.stubFor(
        WireMock.post(urlEqualTo("/autopay/session"))
            .willReturn(
                okJson(
                    """
                    {
                      "status": {
                        "status": "FAILED",
                        "reason": "100",
                        "message": "Invalid autopay configuration",
                        "date": "2026-08-21T10:00:00-05:00"
                      },
                      "requestId": null,
                      "processUrl": null
                    }
                    """)));

    String requestBody =
        """
        {
          "reference": "AUTOPAY-IT-FAIL",
          "description": "Should fail",
          "action": "CREATE",
          "recurring": {
            "type": "FIXED",
            "periodicity": "M",
            "interval": 1,
            "startDate": "2026-12-01"
          },
          "currency": "USD",
          "amount": 100.00,
          "returnUrl": "https://merchant.test/return",
          "ipAddress": "127.0.0.1",
          "userAgent": "TestAgent/1.0"
        }
        """;

    mockMvc
        .perform(
            post("/api/v1/payments/autopays/sessions")
                .with(jwt().jwt(builder -> builder.tokenValue(generateToken())))
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestBody))
        .andExpect(status().isBadGateway())
        .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
        .andExpect(jsonPath("$.title").value("Gateway Error"));

    var savedSession = sessionRepository.findByMerchantReference("AUTOPAY-IT-FAIL");
    org.junit.jupiter.api.Assertions.assertTrue(savedSession.isEmpty());
  }

  @Test
  @DisplayName("returns 502 when PlacetoPay returns 400 error")
  void createAutopaySessionGateway400() throws Exception {
    wireMockServer.stubFor(
        WireMock.post(urlEqualTo("/autopay/session"))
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
          "reference": "AUTOPAY-IT-400",
          "description": "Should get 400",
          "action": "CREATE",
          "recurring": {
            "type": "FIXED",
            "periodicity": "M",
            "interval": 1,
            "startDate": "2026-12-01"
          },
          "currency": "USD",
          "amount": 100.00,
          "returnUrl": "https://merchant.test/return",
          "ipAddress": "127.0.0.1",
          "userAgent": "TestAgent/1.0"
        }
        """;

    mockMvc
        .perform(
            post("/api/v1/payments/autopays/sessions")
                .with(jwt().jwt(builder -> builder.tokenValue(generateToken())))
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestBody))
        .andExpect(status().isBadGateway())
        .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
        .andExpect(jsonPath("$.title").value("Gateway Error"));
  }

  @Test
  @DisplayName("duplicate request with same reference returns 409 and creates only one session")
  void createAutopaySessionDuplicateReturns409() throws Exception {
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
                        "date": "2026-08-21T10:00:00-05:00"
                      },
                      "requestId": 600,
                      "processUrl": "https://checkout-test.placetopay.ec/session/600/autopaydup"
                    }
                    """)));

    String requestBody =
        """
        {
          "reference": "AUTOPAY-IDEM-001",
          "description": "Idempotency test",
          "action": "CREATE",
          "recurring": {
            "type": "FIXED",
            "periodicity": "M",
            "interval": 1,
            "startDate": "2026-12-01"
          },
          "currency": "USD",
          "amount": 100.00,
          "returnUrl": "https://merchant.test/return",
          "ipAddress": "127.0.0.1",
          "userAgent": "TestAgent/1.0"
        }
        """;

    // First request — should succeed
    mockMvc
        .perform(
            post("/api/v1/payments/autopays/sessions")
                .with(jwt().jwt(builder -> builder.tokenValue(generateToken())))
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestBody))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.requestId").value(600));

    // Second request with same reference — should return 409
    mockMvc
        .perform(
            post("/api/v1/payments/autopays/sessions")
                .with(jwt().jwt(builder -> builder.tokenValue(generateToken())))
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestBody))
        .andExpect(status().isConflict())
        .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
        .andExpect(jsonPath("$.title").value("Conflict"))
        .andExpect(jsonPath("$.reference").value("AUTOPAY-IDEM-001"));

    // Verify only one session was persisted
    var sessions = sessionRepository.findAll();
    long count =
        sessions.stream().filter(s -> "AUTOPAY-IDEM-001".equals(s.getMerchantReference())).count();
    org.junit.jupiter.api.Assertions.assertEquals(1, count);

    // Verify PlacetoPay was called only once
    wireMockServer.verify(1, postRequestedFor(urlEqualTo("/autopay/session")));
  }

  @Test
  @DisplayName("gateway failure releases idempotency lock allowing retry")
  void createAutopaySessionGatewayFailureReleasesLock() throws Exception {
    // First call — gateway returns FAILED
    wireMockServer.stubFor(
        WireMock.post(urlEqualTo("/autopay/session"))
            .willReturn(
                okJson(
                    """
                    {
                      "status": {
                        "status": "FAILED",
                        "reason": "100",
                        "message": "Invalid amount",
                        "date": "2026-08-21T10:00:00-05:00"
                      },
                      "requestId": null,
                      "processUrl": null
                    }
                    """)));

    String requestBody =
        """
        {
          "reference": "AUTOPAY-IDEM-RETRY",
          "description": "Retry test",
          "action": "CREATE",
          "recurring": {
            "type": "FIXED",
            "periodicity": "M",
            "interval": 1,
            "startDate": "2026-12-01"
          },
          "currency": "USD",
          "amount": 100.00,
          "returnUrl": "https://merchant.test/return",
          "ipAddress": "127.0.0.1",
          "userAgent": "TestAgent/1.0"
        }
        """;

    // First request — fails with 502
    mockMvc
        .perform(
            post("/api/v1/payments/autopays/sessions")
                .with(jwt().jwt(builder -> builder.tokenValue(generateToken())))
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestBody))
        .andExpect(status().isBadGateway());

    // Now stub gateway to return OK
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
                        "date": "2026-08-21T10:00:00-05:00"
                      },
                      "requestId": 700,
                      "processUrl": "https://checkout-test.placetopay.ec/session/700/autopayretry"
                    }
                    """)));

    // Retry with same reference — should succeed because lock was released
    mockMvc
        .perform(
            post("/api/v1/payments/autopays/sessions")
                .with(jwt().jwt(builder -> builder.tokenValue(generateToken())))
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestBody))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.requestId").value(700))
        .andExpect(jsonPath("$.reference").value("AUTOPAY-IDEM-RETRY"));

    // Verify session was persisted on retry
    var saved = sessionRepository.findByMerchantReference("AUTOPAY-IDEM-RETRY");
    org.junit.jupiter.api.Assertions.assertTrue(saved.isPresent());
    org.junit.jupiter.api.Assertions.assertEquals(700L, saved.get().getRequestId());
  }
}
