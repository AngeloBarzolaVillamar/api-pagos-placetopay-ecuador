package com.placetopay.payments.infrastructure.placetopay;

import static com.github.tomakehurst.wiremock.client.WireMock.*;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;
import static org.junit.jupiter.api.Assertions.*;

import com.github.tomakehurst.wiremock.WireMockServer;
import com.placetopay.payments.infrastructure.placetopay.dto.CreateSessionRequest;
import com.placetopay.payments.infrastructure.placetopay.dto.CreateSessionResponse;
import com.placetopay.payments.infrastructure.placetopay.dto.PaymentRequest;
import com.placetopay.payments.infrastructure.placetopay.dto.PlacetoPayAmount;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import java.math.BigDecimal;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.client.RestClientException;

/**
 * Tests Resilience4j circuit breaker, retry, and timeout on {@link PlacetoPayClient}.
 *
 * <p>Uses the test Spring context (H2, no Redis/RabbitMQ) with AOP enabled so that
 * {@code @CircuitBreaker} and {@code @Retry} annotations are processed by Resilience4j
 * aspects. WireMock stubs the PlacetoPay API with configurable responses and delays.
 *
 * <p>Test-specific properties override retry wait duration (100ms) and read timeout
 * (1s) for faster test execution.
 */
@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.NONE,
    properties = {
      "placetopay.connect-timeout=1000",
      "placetopay.read-timeout=1000",
      "resilience4j.retry.configs.default.wait-duration=100ms",
      "resilience4j.circuitbreaker.configs.default.wait-duration-in-open-state=2s"
    })
@ActiveProfiles("test")
@DisplayName("PlacetoPayClient — Resilience4j Circuit Breaker + Retry + Timeout")
class PlacetoPayResilienceTest {

  private static final WireMockServer wireMockServer =
      new WireMockServer(wireMockConfig().dynamicPort());

  @BeforeAll
  static void startWireMock() {
    wireMockServer.start();
  }

  @DynamicPropertySource
  static void configureProperties(DynamicPropertyRegistry registry) {
    registry.add("placetopay.base-url", wireMockServer::baseUrl);
  }

  @AfterAll
  static void stopWireMock() {
    wireMockServer.stop();
  }

  @Autowired private PlacetoPayClient client;
  @Autowired private CircuitBreakerRegistry circuitBreakerRegistry;

  @BeforeEach
  void setUp() {
    wireMockServer.resetAll();
    circuitBreakerRegistry.circuitBreaker("placetopay").reset();
  }

  private CreateSessionRequest sampleCreateRequest() {
    return new CreateSessionRequest(
        null,
        new PaymentRequest(
            "ORDER-001",
            "Test payment",
            new PlacetoPayAmount("USD", BigDecimal.valueOf(100)),
            false,
            false,
            null,
            null),
        "2026-12-31T23:59:59-05:00",
        "https://example.com/return",
        "https://example.com/cancel",
        "127.0.0.1",
        "TestAgent/1.0",
        "es_EC",
        false,
        false,
        null,
        null);
  }

  @Nested
  @DisplayName("Retry")
  class RetryTests {

    @Test
    @DisplayName("successful call does not retry")
    void successfulCallDoesNotRetry() {
      wireMockServer.stubFor(
          post(urlEqualTo("/api/session"))
              .willReturn(
                  okJson(
                      """
                      {
                        "status": {
                          "status": "OK",
                          "reason": "PC",
                          "message": "Success",
                          "date": "2026-08-18T10:00:00-05:00"
                        },
                        "requestId": 42,
                        "processUrl": "https://checkout-test.placetopay.ec/session/42/abc123"
                      }
                      """)));

      CreateSessionResponse response = client.createSession(sampleCreateRequest());

      assertNotNull(response);
      assertEquals(42L, response.requestId());
      wireMockServer.verify(1, postRequestedFor(urlEqualTo("/api/session")));
    }

    @Test
    @DisplayName("retries 3 times on 5xx error")
    void retriesOn5xx() {
      wireMockServer.stubFor(
          post(urlEqualTo("/api/session"))
              .willReturn(aResponse().withStatus(500).withBody("Internal Server Error")));

      assertThrows(
          PlacetoPayServerException.class, () -> client.createSession(sampleCreateRequest()));

      wireMockServer.verify(3, postRequestedFor(urlEqualTo("/api/session")));
    }

    @Test
    @DisplayName("does not retry on 4xx error")
    void doesNotRetryOn4xx() {
      wireMockServer.stubFor(
          post(urlEqualTo("/api/session"))
              .willReturn(
                  aResponse()
                      .withStatus(400)
                      .withBody(
                          "{\"status\":{\"status\":\"FAILED\",\"message\":\"Invalid request\"}}")));

      assertThrows(
          PlacetoPayClientException.class, () -> client.createSession(sampleCreateRequest()));

      wireMockServer.verify(1, postRequestedFor(urlEqualTo("/api/session")));
    }
  }

  @Nested
  @DisplayName("Circuit Breaker")
  class CircuitBreakerTests {

    @Test
    @DisplayName("circuit opens after 5 consecutive 5xx failures")
    void circuitOpensAfterFailures() {
      wireMockServer.stubFor(
          post(urlEqualTo("/api/session"))
              .willReturn(aResponse().withStatus(500).withBody("Internal Server Error")));

      // Make 5 failing calls — each triggers 3 retry attempts = 15 HTTP requests
      // CB minimum-number-of-calls=5, failure-rate-threshold=50%
      // After 5 calls at 100% failure rate, circuit opens
      for (int i = 0; i < 5; i++) {
        assertThrows(
            PlacetoPayServerException.class,
            () -> client.createSession(sampleCreateRequest()),
            "Call " + (i + 1) + " should fail with PlacetoPayServerException");
      }

      // 6th call should be rejected by open circuit
      assertThrows(
          PlacetoPayCircuitOpenException.class,
          () -> client.createSession(sampleCreateRequest()),
          "6th call should fail with PlacetoPayCircuitOpenException");

      // Verify no HTTP request was made for the 6th call (circuit open)
      wireMockServer.verify(15, postRequestedFor(urlEqualTo("/api/session")));
    }
  }

  @Nested
  @DisplayName("Timeout")
  class TimeoutTests {

    @Test
    @DisplayName("read timeout throws RestClientException after 1s")
    void readTimeoutThrowsException() {
      wireMockServer.stubFor(
          post(urlEqualTo("/api/session"))
              .willReturn(aResponse().withStatus(200).withFixedDelay(3000).withBody("{}")));

      // With 1s read timeout, each attempt times out after 1s
      // RestClientException is retryable, so 3 attempts total (~3.2s)
      assertThrows(RestClientException.class, () -> client.createSession(sampleCreateRequest()));

      wireMockServer.verify(3, postRequestedFor(urlEqualTo("/api/session")));
    }
  }
}
