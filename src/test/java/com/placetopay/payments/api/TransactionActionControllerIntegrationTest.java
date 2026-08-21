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
import com.placetopay.payments.infrastructure.persistence.PaymentTransactionEntity;
import com.placetopay.payments.infrastructure.persistence.PaymentTransactionRepository;
import com.placetopay.payments.infrastructure.persistence.TransactionActionRepository;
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
 * Integration test for POST /api/v1/payments/transactions/{internalReference}/{action}.
 *
 * <p>Uses MockMvc with real Spring context, WireMock for PlacetoPay API stubbing, and
 * Testcontainers PostgreSQL for persistence verification.
 */
@SpringBootTest
@ActiveProfiles("testcontainers")
@DisplayName("TransactionActionController — POST /api/v1/payments/transactions/{ref}/{action}")
class TransactionActionControllerIntegrationTest {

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
  @Autowired private InMemoryIdempotencyAdapter idempotencyAdapter;

  private MockMvc mockMvc;

  /**
   * Inserts a session and a transaction entity into the DB for action tests.
   *
   * @param internalReference PlacetoPay internal reference
   * @param status transaction status (APPROVED, PENDING, etc.)
   * @return the persisted transaction entity
   */
  private PaymentTransactionEntity insertTransaction(Long internalReference, String status) {
    OffsetDateTime now = OffsetDateTime.now();
    UUID sessionId = UUID.randomUUID();

    PaymentSessionEntity session =
        PaymentSessionEntity.builder()
            .id(sessionId)
            .requestId(99L)
            .merchantReference("ORDER-TXN-ACTION")
            .sessionType("PAYMENT")
            .status("APPROVED")
            .processUrl("https://checkout-test.placetopay.ec/session/99/abc")
            .description("Test session for transaction actions")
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
    sessionRepository.save(session);

    PaymentTransactionEntity txn =
        PaymentTransactionEntity.builder()
            .id(UUID.randomUUID())
            .paymentSessionId(sessionId)
            .internalReference(internalReference)
            .reference("ORDER-TXN-ACTION")
            .status(status)
            .paymentMethod("visa")
            .paymentMethodName("Visa")
            .issuerName("Test Bank")
            .franchise("PS_VS")
            .authorizationCode("AUTH123")
            .receipt("R001")
            .refunded(false)
            .amountFromCurrency("USD")
            .amountFromTotal(new BigDecimal("100.00"))
            .amountToCurrency("USD")
            .amountToTotal(new BigDecimal("100.00"))
            .amountFactor(BigDecimal.ONE)
            .rawResponse("{}")
            .createdAt(now)
            .build();
    return transactionRepository.save(txn);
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
    sessionRepository.deleteAll();
    idempotencyAdapter.clear();
  }

  // --- POST /api/v1/payments/transactions/{internalReference}/reverse ---

  @Test
  @DisplayName("POST reverse on APPROVED transaction returns 200 with APPROVED status")
  void reverseApprovedTransactionSuccess() throws Exception {
    insertTransaction(12345L, "APPROVED");

    wireMockServer.stubFor(
        WireMock.post(urlEqualTo("/api/transaction"))
            .willReturn(
                okJson(
                    """
                    {
                      "status": {"status": "APPROVED", "reason": "00", "message": "Transaction reversed", "date": "2026-08-19T10:00:00-05:00"},
                      "internalReference": 12345,
                      "reference": "ORDER-TXN-ACTION",
                      "paymentMethod": "visa",
                      "paymentMethodName": "Visa",
                      "issuerName": "Test Bank",
                      "franchise": "PS_VS",
                      "authorization": "AUTH123",
                      "receipt": "R001",
                      "refunded": true,
                      "amount": {
                        "from": {"currency": "USD", "total": 100.00},
                        "to": {"currency": "USD", "total": 100.00},
                        "factor": 1
                      }
                    }
                    """)));

    mockMvc
        .perform(
            post("/api/v1/payments/transactions/12345/reverse")
                .with(jwt().jwt(builder -> builder.tokenValue(generateToken()))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.internalReference").value(12345))
        .andExpect(jsonPath("$.action").value("reverse"))
        .andExpect(jsonPath("$.status").value("APPROVED"))
        .andExpect(jsonPath("$.authorization").value("AUTH123"));

    var actions = transactionActionRepository.findByInternalReference(12345L);
    org.junit.jupiter.api.Assertions.assertEquals(1, actions.size());
    org.junit.jupiter.api.Assertions.assertEquals("reverse", actions.get(0).getAction());
  }

  // --- POST /api/v1/payments/transactions/{internalReference}/checkout ---

  @Test
  @DisplayName("POST checkout on preauthorized transaction returns 200 with APPROVED status")
  void checkoutPreauthorizedTransactionSuccess() throws Exception {
    insertTransaction(12346L, "APPROVED");

    wireMockServer.stubFor(
        WireMock.post(urlEqualTo("/api/transaction"))
            .willReturn(
                okJson(
                    """
                    {
                      "status": {"status": "APPROVED", "reason": "00", "message": "Checkout completed", "date": "2026-08-19T11:00:00-05:00"},
                      "internalReference": 12346,
                      "reference": "ORDER-TXN-ACTION",
                      "paymentMethod": "visa",
                      "paymentMethodName": "Visa",
                      "issuerName": "Test Bank",
                      "franchise": "PS_VS",
                      "authorization": "AUTH456",
                      "receipt": "R002",
                      "refunded": false,
                      "amount": {
                        "from": {"currency": "USD", "total": 200.00},
                        "to": {"currency": "USD", "total": 200.00},
                        "factor": 1
                      }
                    }
                    """)));

    String requestBody =
        """
        {
          "amountCurrency": "USD",
          "amountTotal": 200.00
        }
        """;

    mockMvc
        .perform(
            post("/api/v1/payments/transactions/12346/checkout")
                .with(jwt().jwt(builder -> builder.tokenValue(generateToken())))
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestBody))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.internalReference").value(12346))
        .andExpect(jsonPath("$.action").value("checkout"))
        .andExpect(jsonPath("$.status").value("APPROVED"))
        .andExpect(jsonPath("$.amountCurrency").value("USD"))
        .andExpect(jsonPath("$.amountTotal").value(200.00));

    var actions = transactionActionRepository.findByInternalReference(12346L);
    org.junit.jupiter.api.Assertions.assertEquals(1, actions.size());
    org.junit.jupiter.api.Assertions.assertEquals("checkout", actions.get(0).getAction());
  }

  // --- POST /api/v1/payments/transactions/{internalReference}/reauthorization ---

  @Test
  @DisplayName("POST reauthorization adjusts amount and returns 200 with APPROVED status")
  void reauthorizationAdjustsAmountSuccess() throws Exception {
    insertTransaction(12347L, "APPROVED");

    wireMockServer.stubFor(
        WireMock.post(urlEqualTo("/api/transaction"))
            .willReturn(
                okJson(
                    """
                    {
                      "status": {"status": "APPROVED", "reason": "00", "message": "Reauthorization completed", "date": "2026-08-19T12:00:00-05:00"},
                      "internalReference": 12347,
                      "reference": "ORDER-TXN-ACTION",
                      "paymentMethod": "visa",
                      "paymentMethodName": "Visa",
                      "issuerName": "Test Bank",
                      "franchise": "PS_VS",
                      "authorization": "AUTH789",
                      "receipt": "R003",
                      "refunded": false,
                      "amount": {
                        "from": {"currency": "USD", "total": 150.00},
                        "to": {"currency": "USD", "total": 150.00},
                        "factor": 1
                      }
                    }
                    """)));

    String requestBody =
        """
        {
          "amountCurrency": "USD",
          "amountTotal": 150.00
        }
        """;

    mockMvc
        .perform(
            post("/api/v1/payments/transactions/12347/reauthorization")
                .with(jwt().jwt(builder -> builder.tokenValue(generateToken())))
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestBody))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.internalReference").value(12347))
        .andExpect(jsonPath("$.action").value("reauthorization"))
        .andExpect(jsonPath("$.status").value("APPROVED"))
        .andExpect(jsonPath("$.amountTotal").value(150.00));

    var actions = transactionActionRepository.findByInternalReference(12347L);
    org.junit.jupiter.api.Assertions.assertEquals(1, actions.size());
    org.junit.jupiter.api.Assertions.assertEquals("reauthorization", actions.get(0).getAction());
  }

  // --- POST /api/v1/payments/transactions/{internalReference}/confirm ---

  @Test
  @DisplayName("POST confirm on PENDING_CONFIRMATION transaction returns 200 with APPROVED")
  void confirmPendingTransactionSuccess() throws Exception {
    insertTransaction(12348L, "PENDING");

    wireMockServer.stubFor(
        WireMock.post(urlEqualTo("/api/transaction"))
            .willReturn(
                okJson(
                    """
                    {
                      "status": {"status": "APPROVED", "reason": "00", "message": "Transaction confirmed", "date": "2026-08-19T13:00:00-05:00"},
                      "internalReference": 12348,
                      "reference": "ORDER-TXN-ACTION",
                      "paymentMethod": "visa",
                      "paymentMethodName": "Visa",
                      "issuerName": "Test Bank",
                      "franchise": "PS_VS",
                      "authorization": "AUTHCONF",
                      "receipt": "R004",
                      "refunded": false,
                      "amount": {
                        "from": {"currency": "USD", "total": 100.00},
                        "to": {"currency": "USD", "total": 100.00},
                        "factor": 1
                      }
                    }
                    """)));

    mockMvc
        .perform(
            post("/api/v1/payments/transactions/12348/confirm")
                .with(jwt().jwt(builder -> builder.tokenValue(generateToken()))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.internalReference").value(12348))
        .andExpect(jsonPath("$.action").value("confirm"))
        .andExpect(jsonPath("$.status").value("APPROVED"));

    var actions = transactionActionRepository.findByInternalReference(12348L);
    org.junit.jupiter.api.Assertions.assertEquals(1, actions.size());
    org.junit.jupiter.api.Assertions.assertEquals("confirm", actions.get(0).getAction());
  }

  // --- POST /api/v1/payments/transactions/{internalReference}/cancel ---

  @Test
  @DisplayName("POST cancel on PENDING_CONFIRMATION transaction returns 200 with REJECTED")
  void cancelPendingTransactionSuccess() throws Exception {
    insertTransaction(12349L, "PENDING");

    wireMockServer.stubFor(
        WireMock.post(urlEqualTo("/api/transaction"))
            .willReturn(
                okJson(
                    """
                    {
                      "status": {"status": "REJECTED", "reason": "MC", "message": "Transaction cancelled by merchant", "date": "2026-08-19T14:00:00-05:00"},
                      "internalReference": 12349,
                      "reference": "ORDER-TXN-ACTION",
                      "paymentMethod": "visa",
                      "paymentMethodName": "Visa",
                      "issuerName": "Test Bank",
                      "franchise": "PS_VS",
                      "authorization": "AUTHCANCEL",
                      "receipt": "R005",
                      "refunded": false,
                      "amount": {
                        "from": {"currency": "USD", "total": 100.00},
                        "to": {"currency": "USD", "total": 100.00},
                        "factor": 1
                      }
                    }
                    """)));

    mockMvc
        .perform(
            post("/api/v1/payments/transactions/12349/cancel")
                .with(jwt().jwt(builder -> builder.tokenValue(generateToken()))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.internalReference").value(12349))
        .andExpect(jsonPath("$.action").value("cancel"))
        .andExpect(jsonPath("$.status").value("REJECTED"));

    var actions = transactionActionRepository.findByInternalReference(12349L);
    org.junit.jupiter.api.Assertions.assertEquals(1, actions.size());
    org.junit.jupiter.api.Assertions.assertEquals("cancel", actions.get(0).getAction());
  }

  // --- Error cases ---

  @Test
  @DisplayName("POST action on non-existent transaction returns 404")
  void actionOnNonExistentTransactionReturns404() throws Exception {
    mockMvc
        .perform(
            post("/api/v1/payments/transactions/99999/reverse")
                .with(jwt().jwt(builder -> builder.tokenValue(generateToken()))))
        .andExpect(status().isNotFound())
        .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
        .andExpect(jsonPath("$.title").value("Not Found"))
        .andExpect(jsonPath("$.internalReference").value(99999));
  }

  @Test
  @DisplayName("POST checkout without amount returns 400")
  void checkoutWithoutAmountReturns400() throws Exception {
    insertTransaction(12350L, "APPROVED");

    mockMvc
        .perform(
            post("/api/v1/payments/transactions/12350/checkout")
                .with(jwt().jwt(builder -> builder.tokenValue(generateToken())))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}"))
        .andExpect(status().isBadRequest())
        .andExpect(content().contentTypeCompatibleWith("application/problem+json"));
  }

  @Test
  @DisplayName("POST checkout with invalid currency format returns 400")
  void checkoutWithInvalidCurrencyFormatReturns400() throws Exception {
    insertTransaction(12352L, "APPROVED");

    String requestBody =
        """
        {
          "amountCurrency": "USDD",
          "amountTotal": 100.00
        }
        """;

    mockMvc
        .perform(
            post("/api/v1/payments/transactions/12352/checkout")
                .with(jwt().jwt(builder -> builder.tokenValue(generateToken())))
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestBody))
        .andExpect(status().isBadRequest())
        .andExpect(content().contentTypeCompatibleWith("application/problem+json"));
  }

  @Test
  @DisplayName("POST with invalid action returns 400")
  void invalidActionReturns400() throws Exception {
    mockMvc
        .perform(
            post("/api/v1/payments/transactions/12345/invalid")
                .with(jwt().jwt(builder -> builder.tokenValue(generateToken()))))
        .andExpect(status().isBadRequest())
        .andExpect(content().contentTypeCompatibleWith("application/problem+json"));
  }

  @Test
  @DisplayName("POST without auth token returns 401")
  void actionUnauthenticated() throws Exception {
    mockMvc
        .perform(post("/api/v1/payments/transactions/12345/reverse"))
        .andExpect(status().isUnauthorized())
        .andExpect(content().contentTypeCompatibleWith("application/problem+json"));
  }

  @Test
  @DisplayName("POST action when PlacetoPay returns FAILED status returns 502")
  void actionGatewayRejects() throws Exception {
    insertTransaction(12351L, "APPROVED");

    wireMockServer.stubFor(
        WireMock.post(urlEqualTo("/api/transaction"))
            .willReturn(
                okJson(
                    """
                    {
                      "status": {"status": "FAILED", "reason": "request_not_valid", "message": "The action [reverse] is not supported for this session", "date": "2026-08-19T15:00:00-05:00"},
                      "internalReference": 12351,
                      "reference": "ORDER-TXN-ACTION",
                      "paymentMethod": "visa",
                      "paymentMethodName": "Visa",
                      "issuerName": "Test Bank",
                      "franchise": "PS_VS",
                      "authorization": null,
                      "receipt": "R006",
                      "refunded": false,
                      "amount": null
                    }
                    """)));

    mockMvc
        .perform(
            post("/api/v1/payments/transactions/12351/reverse")
                .with(jwt().jwt(builder -> builder.tokenValue(generateToken()))))
        .andExpect(status().isBadGateway())
        .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
        .andExpect(jsonPath("$.title").value("Gateway Error"))
        .andExpect(jsonPath("$.action").value("reverse"));

    // Verify PlacetoPay was called
    wireMockServer.verify(1, postRequestedFor(urlEqualTo("/api/transaction")));
  }
}
