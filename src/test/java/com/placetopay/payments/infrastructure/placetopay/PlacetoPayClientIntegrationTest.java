package com.placetopay.payments.infrastructure.placetopay;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import com.placetopay.payments.infrastructure.placetopay.dto.CancelSessionResponse;
import com.placetopay.payments.infrastructure.placetopay.dto.CreateSessionRequest;
import com.placetopay.payments.infrastructure.placetopay.dto.CreateSessionResponse;
import com.placetopay.payments.infrastructure.placetopay.dto.PaymentRequest;
import com.placetopay.payments.infrastructure.placetopay.dto.PlacetoPayAmount;
import com.placetopay.payments.infrastructure.placetopay.dto.QuerySessionResponse;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.web.client.RestClient;

/**
 * Integration test against the real PlacetoPay sandbox API.
 *
 * <p>This test is only executed when the environment variables
 * {@code PLACETOPAY_LOGIN} and {@code PLACETOPAY_SECRET_KEY} are set.
 * It exercises the full lifecycle: create → query → cancel.
 *
 * <p>Run with:
 * <pre>
 * $env:PLACETOPAY_LOGIN="..."; $env:PLACETOPAY_SECRET_KEY="..."; $env:PLACETOPAY_BASE_URL="https://checkout-test.placetopay.ec"
 * mvn test -Dtest=PlacetoPayClientIntegrationTest -Dsurefire.useFile=false
 * </pre>
 */
@DisplayName("PlacetoPayClient — Integration test against sandbox API")
@EnabledIfEnvironmentVariable(
    named = "PLACETOPAY_LOGIN",
    matches = ".+",
    disabledReason = "PLACETOPAY_LOGIN not set — skipping real API integration test")
@EnabledIfEnvironmentVariable(
    named = "PLACETOPAY_SECRET_KEY",
    matches = ".+",
    disabledReason = "PLACETOPAY_SECRET_KEY not set — skipping real API integration test")
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class PlacetoPayClientIntegrationTest {

  private static PlacetoPayClient client;
  private static long createdRequestId;

  @BeforeAll
  static void setupClient() {
    String login = System.getenv("PLACETOPAY_LOGIN");
    String secretKey = System.getenv("PLACETOPAY_SECRET_KEY");
    String baseUrl =
        System.getenv().getOrDefault("PLACETOPAY_BASE_URL", "https://checkout-test.placetopay.ec");

    RestClient restClient =
        RestClient.builder()
            .baseUrl(baseUrl)
            .defaultHeader("Content-Type", "application/json")
            .defaultHeader("Accept", "application/json")
            .build();

    PlacetoPayAuthFactory authFactory = new PlacetoPayAuthFactory(login, secretKey);
    client = new PlacetoPayClient(restClient, authFactory);
  }

  @Test
  @Order(1)
  @DisplayName("createSession returns requestId and processUrl from real API")
  void createSessionReturnsRealData() {
    String expiration =
        OffsetDateTime.now().plusMinutes(15).format(DateTimeFormatter.ISO_OFFSET_DATE_TIME);

    CreateSessionRequest request =
        new CreateSessionRequest(
            null,
            new PaymentRequest(
                "TEST-" + System.currentTimeMillis(),
                "Integration test payment",
                new PlacetoPayAmount("USD", BigDecimal.valueOf(1)),
                false,
                false,
                null,
                null),
            expiration,
            "https://example.com/return",
            "https://example.com/cancel",
            "127.0.0.1",
            "JUnit/1.0",
            "es_EC",
            false,
            false,
            null,
            null);

    CreateSessionResponse response = client.createSession(request);

    assertNotNull(response);
    assertNotNull(response.status());
    assertEquals(
        "OK",
        response.status().status(),
        "Expected OK status but got: "
            + response.status().status()
            + " — reason: "
            + response.status().reason()
            + " — message: "
            + response.status().message());
    assertTrue(response.requestId() > 0, "requestId should be positive");
    assertNotNull(response.processUrl());
    assertTrue(
        response.processUrl().contains("/session/"),
        "processUrl should contain /session/ but was: " + response.processUrl());

    createdRequestId = response.requestId();
    System.out.println(
        "[Integration] Created session requestId="
            + createdRequestId
            + " processUrl="
            + response.processUrl());
  }

  @Test
  @Order(2)
  @DisplayName("querySession returns session status from real API")
  void querySessionReturnsRealData() {
    assumeTrue(createdRequestId > 0, "createSession must have run first");

    QuerySessionResponse response = client.querySession(createdRequestId);

    assertNotNull(response);
    assertEquals(createdRequestId, response.requestId());
    assertNotNull(response.status());
    assertNotNull(response.status().status());
    System.out.println(
        "[Integration] Queried session "
            + createdRequestId
            + " status="
            + response.status().status());
  }

  @Test
  @Order(3)
  @DisplayName("cancelSession returns cancelled status from real API")
  void cancelSessionReturnsRealData() {
    assumeTrue(createdRequestId > 0, "createSession must have run first");

    CancelSessionResponse response = client.cancelSession(createdRequestId);

    assertNotNull(response);
    assertNotNull(response.status());
    assertEquals(
        "OK",
        response.status().status(),
        "Expected OK status for cancel but got: "
            + response.status().status()
            + " — message: "
            + response.status().message());
    assertNotNull(response.session());
    assertEquals(
        "REJECTED",
        response.session().status().status(),
        "Session should be REJECTED after cancel but was: " + response.session().status().status());
    System.out.println(
        "[Integration] Cancelled session "
            + createdRequestId
            + " — session status="
            + response.session().status().status());
  }
}
