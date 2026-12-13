package com.placetopay.payments.api;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.placetopay.payments.infrastructure.persistence.PaymentAutopayEntity;
import com.placetopay.payments.infrastructure.persistence.PaymentAutopayRepository;
import com.placetopay.payments.infrastructure.persistence.PaymentSessionEntity;
import com.placetopay.payments.infrastructure.persistence.PaymentSessionRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;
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
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

/**
 * Integration test for GET /api/v1/payments/autopays and GET /api/v1/payments/autopays/{reference}.
 *
 * <p>Uses MockMvc with real Spring context and Testcontainers PostgreSQL for persistence.
 * No WireMock needed — these are local DB queries without gateway calls.
 */
@SpringBootTest
@ActiveProfiles("testcontainers")
@DisplayName("AutopayQueryController — GET /api/v1/payments/autopays")
class AutopayQueryControllerIntegrationTest {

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

  @BeforeEach
  void setUp() {
    mockMvc =
        MockMvcBuilders.webAppContextSetup(webApplicationContext)
            .addFilters(springSecurityFilterChain)
            .build();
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
      String recurringType,
      OffsetDateTime createdAt) {
    return autopayRepository.save(
        PaymentAutopayEntity.builder()
            .id(UUID.randomUUID())
            .paymentSessionId(sessionId)
            .autopayId(UUID.randomUUID().toString())
            .status(status)
            .reference(reference)
            .description("Test autopay " + reference)
            .action("CREATE")
            .recurringType(recurringType)
            .periodicity("M")
            .interval(1)
            .currency("USD")
            .amountTotal(new BigDecimal("100.00"))
            .createdAt(createdAt)
            .build());
  }

  @Test
  @DisplayName("GET /{reference} returns 200 with autopay details when found")
  void getByReferenceReturns200() throws Exception {
    PaymentSessionEntity session = createSession("SESSION-Q-001");
    createAutopay(
        session.getId(), "AUTOPAY-Q-001", "PENDING", "FIXED", OffsetDateTime.now(ZoneOffset.UTC));

    mockMvc
        .perform(
            get("/api/v1/payments/autopays/AUTOPAY-Q-001")
                .with(jwt().jwt(builder -> builder.tokenValue(generateToken())))
                .accept(MediaType.APPLICATION_JSON))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.reference").value("AUTOPAY-Q-001"))
        .andExpect(jsonPath("$.status").value("PENDING"))
        .andExpect(jsonPath("$.recurringType").value("FIXED"))
        .andExpect(jsonPath("$.currency").value("USD"))
        .andExpect(jsonPath("$.id").exists())
        .andExpect(jsonPath("$.paymentSessionId").exists());
  }

  @Test
  @DisplayName("GET /{reference} returns 404 when autopay not found")
  void getByReferenceReturns404() throws Exception {
    mockMvc
        .perform(
            get("/api/v1/payments/autopays/NONEXISTENT-REF")
                .with(jwt().jwt(builder -> builder.tokenValue(generateToken())))
                .accept(MediaType.APPLICATION_JSON))
        .andExpect(status().isNotFound())
        .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
        .andExpect(jsonPath("$.title").value("Not Found"))
        .andExpect(jsonPath("$.reference").value("NONEXISTENT-REF"));
  }

  @Test
  @DisplayName("GET / returns 200 with paginated list of autopays")
  void listReturnsPaginatedAutopays() throws Exception {
    PaymentSessionEntity session = createSession("SESSION-LIST-001");
    createAutopay(
        session.getId(), "AUTO-LIST-001", "PENDING", "FIXED", OffsetDateTime.now(ZoneOffset.UTC));
    createAutopay(
        session.getId(),
        "AUTO-LIST-002",
        "APPROVED",
        "TOTAL_BALANCE",
        OffsetDateTime.now(ZoneOffset.UTC));
    createAutopay(
        session.getId(),
        "AUTO-LIST-003",
        "PENDING",
        "MINIMUM_BALANCE",
        OffsetDateTime.now(ZoneOffset.UTC));

    mockMvc
        .perform(
            get("/api/v1/payments/autopays")
                .with(jwt().jwt(builder -> builder.tokenValue(generateToken())))
                .param("page", "0")
                .param("size", "10")
                .accept(MediaType.APPLICATION_JSON))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.content").isArray())
        .andExpect(jsonPath("$.content.length()").value(3))
        .andExpect(jsonPath("$.page").value(0))
        .andExpect(jsonPath("$.size").value(10))
        .andExpect(jsonPath("$.totalElements").value(3))
        .andExpect(jsonPath("$.totalPages").value(1));
  }

  @Test
  @DisplayName("GET /?status=PENDING filters autopays by status")
  void listFiltersByStatus() throws Exception {
    PaymentSessionEntity session = createSession("SESSION-STATUS-001");
    createAutopay(
        session.getId(), "AUTO-STATUS-001", "PENDING", "FIXED", OffsetDateTime.now(ZoneOffset.UTC));
    createAutopay(
        session.getId(),
        "AUTO-STATUS-002",
        "APPROVED",
        "FIXED",
        OffsetDateTime.now(ZoneOffset.UTC));
    createAutopay(
        session.getId(), "AUTO-STATUS-003", "PENDING", "FIXED", OffsetDateTime.now(ZoneOffset.UTC));

    mockMvc
        .perform(
            get("/api/v1/payments/autopays")
                .with(jwt().jwt(builder -> builder.tokenValue(generateToken())))
                .param("status", "PENDING")
                .accept(MediaType.APPLICATION_JSON))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.content.length()").value(2))
        .andExpect(jsonPath("$.content[0].status").value("PENDING"))
        .andExpect(jsonPath("$.content[1].status").value("PENDING"));
  }

  @Test
  @DisplayName("GET /?reference=AUTO-LIST filters autopays by reference (partial match)")
  void listFiltersByReference() throws Exception {
    PaymentSessionEntity session = createSession("SESSION-REF-001");
    createAutopay(
        session.getId(),
        "AUTO-REF-AAA-001",
        "PENDING",
        "FIXED",
        OffsetDateTime.now(ZoneOffset.UTC));
    createAutopay(
        session.getId(),
        "AUTO-REF-BBB-002",
        "APPROVED",
        "FIXED",
        OffsetDateTime.now(ZoneOffset.UTC));
    createAutopay(
        session.getId(),
        "AUTO-REF-AAA-003",
        "PENDING",
        "FIXED",
        OffsetDateTime.now(ZoneOffset.UTC));

    mockMvc
        .perform(
            get("/api/v1/payments/autopays")
                .with(jwt().jwt(builder -> builder.tokenValue(generateToken())))
                .param("reference", "AUTO-REF-AAA")
                .accept(MediaType.APPLICATION_JSON))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.content.length()").value(2))
        .andExpect(jsonPath("$.content[0].reference").value("AUTO-REF-AAA-003"))
        .andExpect(jsonPath("$.content[1].reference").value("AUTO-REF-AAA-001"));
  }

  @Test
  @DisplayName("GET /?dateFrom=&dateTo= filters autopays by creation date range")
  void listFiltersByDateRange() throws Exception {
    PaymentSessionEntity session = createSession("SESSION-DATE-001");
    OffsetDateTime oldDate = OffsetDateTime.of(2025, 1, 15, 10, 0, 0, 0, ZoneOffset.UTC);
    OffsetDateTime midDate = OffsetDateTime.of(2026, 6, 15, 10, 0, 0, 0, ZoneOffset.UTC);
    OffsetDateTime newDate = OffsetDateTime.of(2026, 8, 20, 10, 0, 0, 0, ZoneOffset.UTC);

    createAutopay(session.getId(), "AUTO-DATE-001", "PENDING", "FIXED", oldDate);
    createAutopay(session.getId(), "AUTO-DATE-002", "APPROVED", "FIXED", midDate);
    createAutopay(session.getId(), "AUTO-DATE-003", "PENDING", "FIXED", newDate);

    mockMvc
        .perform(
            get("/api/v1/payments/autopays")
                .with(jwt().jwt(builder -> builder.tokenValue(generateToken())))
                .param("dateFrom", "2026-01-01")
                .param("dateTo", "2026-12-31")
                .accept(MediaType.APPLICATION_JSON))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.content.length()").value(2))
        .andExpect(jsonPath("$.content[0].reference").value("AUTO-DATE-003"))
        .andExpect(jsonPath("$.content[1].reference").value("AUTO-DATE-002"));
  }

  @Test
  @DisplayName("GET / returns empty page when no autopays match filters")
  void listReturnsEmptyWhenNoMatch() throws Exception {
    PaymentSessionEntity session = createSession("SESSION-EMPTY-001");
    createAutopay(
        session.getId(), "AUTO-EMPTY-001", "PENDING", "FIXED", OffsetDateTime.now(ZoneOffset.UTC));

    mockMvc
        .perform(
            get("/api/v1/payments/autopays")
                .with(jwt().jwt(builder -> builder.tokenValue(generateToken())))
                .param("status", "CANCELLED")
                .accept(MediaType.APPLICATION_JSON))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.content").isArray())
        .andExpect(jsonPath("$.content.length()").value(0))
        .andExpect(jsonPath("$.totalElements").value(0));
  }

  @Test
  @DisplayName("GET / returns 401 when no auth token is provided")
  void listUnauthenticated() throws Exception {
    mockMvc
        .perform(get("/api/v1/payments/autopays").accept(MediaType.APPLICATION_JSON))
        .andExpect(status().isUnauthorized())
        .andExpect(content().contentTypeCompatibleWith("application/problem+json"));
  }

  @Test
  @DisplayName("GET /{reference} returns 401 when no auth token is provided")
  void getByReferenceUnauthenticated() throws Exception {
    mockMvc
        .perform(get("/api/v1/payments/autopays/SOME-REF").accept(MediaType.APPLICATION_JSON))
        .andExpect(status().isUnauthorized())
        .andExpect(content().contentTypeCompatibleWith("application/problem+json"));
  }

  @Test
  @DisplayName("GET / with combined filters (status + reference) returns matching autopays")
  void listWithCombinedFilters() throws Exception {
    PaymentSessionEntity session = createSession("SESSION-COMBINED-001");
    createAutopay(
        session.getId(),
        "AUTO-COMB-PENDING-001",
        "PENDING",
        "FIXED",
        OffsetDateTime.now(ZoneOffset.UTC));
    createAutopay(
        session.getId(),
        "AUTO-COMB-APPROVED-001",
        "APPROVED",
        "FIXED",
        OffsetDateTime.now(ZoneOffset.UTC));
    createAutopay(
        session.getId(),
        "AUTO-COMB-PENDING-002",
        "PENDING",
        "FIXED",
        OffsetDateTime.now(ZoneOffset.UTC));

    mockMvc
        .perform(
            get("/api/v1/payments/autopays")
                .with(jwt().jwt(builder -> builder.tokenValue(generateToken())))
                .param("status", "PENDING")
                .param("reference", "AUTO-COMB-PENDING")
                .accept(MediaType.APPLICATION_JSON))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.content.length()").value(2))
        .andExpect(jsonPath("$.content[0].status").value("PENDING"))
        .andExpect(jsonPath("$.content[1].status").value("PENDING"));
  }
}
