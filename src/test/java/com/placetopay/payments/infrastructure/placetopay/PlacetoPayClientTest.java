package com.placetopay.payments.infrastructure.placetopay;

import static com.github.tomakehurst.wiremock.client.WireMock.*;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;
import static org.junit.jupiter.api.Assertions.*;

import com.github.tomakehurst.wiremock.WireMockServer;
import com.placetopay.payments.infrastructure.placetopay.dto.CancelSessionResponse;
import com.placetopay.payments.infrastructure.placetopay.dto.CreateSessionRequest;
import com.placetopay.payments.infrastructure.placetopay.dto.CreateSessionResponse;
import com.placetopay.payments.infrastructure.placetopay.dto.PaymentRequest;
import com.placetopay.payments.infrastructure.placetopay.dto.PlacetoPayAmount;
import com.placetopay.payments.infrastructure.placetopay.dto.QuerySessionResponse;
import java.math.BigDecimal;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@link PlacetoPayClient} using WireMock to stub the PlacetoPay API.
 *
 * <p>These tests start a standalone WireMock server and point the client at it by
 * constructing the RestClient with the WireMock base URL. Each test stubs the
 * relevant endpoint and verifies the deserialized response.
 */
@DisplayName("PlacetoPayClient — RestClient with WireMock")
class PlacetoPayClientTest {

  private static WireMockServer wireMockServer;
  private static PlacetoPayClient client;

  @BeforeAll
  static void startWireMock() {
    wireMockServer = new WireMockServer(wireMockConfig().dynamicPort());
    wireMockServer.start();
    configureFor("localhost", wireMockServer.port());

    org.springframework.web.client.RestClient restClient =
        org.springframework.web.client.RestClient.builder()
            .baseUrl(wireMockServer.baseUrl())
            .defaultHeader("Content-Type", "application/json")
            .defaultHeader("Accept", "application/json")
            .build();

    PlacetoPayAuthFactory authFactory = new PlacetoPayAuthFactory("testLogin", "testSecret");
    client = new PlacetoPayClient(restClient, authFactory);
  }

  @AfterAll
  static void stopWireMock() {
    if (wireMockServer != null) {
      wireMockServer.stop();
    }
  }

  @BeforeEach
  void resetStubs() {
    wireMockServer.resetAll();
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
  @DisplayName("createSession()")
  class CreateSession {

    @Test
    @DisplayName("returns requestId and processUrl on success")
    void returnsRequestIdAndProcessUrl() {
      wireMockServer.stubFor(
          post(urlEqualTo("/api/session"))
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

      CreateSessionResponse response = client.createSession(sampleCreateRequest());

      assertNotNull(response);
      assertEquals(42L, response.requestId());
      assertEquals("https://checkout-test.placetopay.ec/session/42/abc123", response.processUrl());
      assertEquals("OK", response.status().status());
    }

    @Test
    @DisplayName("throws PlacetoPayClientException on 400 error")
    void throwsOn400() {
      wireMockServer.stubFor(
          post(urlEqualTo("/api/session"))
              .willReturn(
                  aResponse()
                      .withStatus(400)
                      .withHeader("Content-Type", "application/json")
                      .withBody(
                          "{\"status\":{\"status\":\"FAILED\",\"reason\":\"100\",\"message\":\"Invalid"
                              + " request\"}}")));

      PlacetoPayClientException ex =
          assertThrows(
              PlacetoPayClientException.class, () -> client.createSession(sampleCreateRequest()));
      assertEquals(400, ex.getStatusCode());
    }

    @Test
    @DisplayName("throws PlacetoPayClientException on 500 error")
    void throwsOn500() {
      wireMockServer.stubFor(
          post(urlEqualTo("/api/session"))
              .willReturn(aResponse().withStatus(500).withBody("Internal Server Error")));

      PlacetoPayClientException ex =
          assertThrows(
              PlacetoPayClientException.class, () -> client.createSession(sampleCreateRequest()));
      assertEquals(500, ex.getStatusCode());
    }
  }

  @Nested
  @DisplayName("querySession()")
  class QuerySession {

    @Test
    @DisplayName("returns session status and payment info on success")
    void returnsSessionStatus() {
      wireMockServer.stubFor(
          post(urlEqualTo("/api/session/42"))
              .willReturn(
                  okJson(
                      """
                      {
                        "requestId": 42,
                        "status": {
                          "status": "APPROVED",
                          "reason": "00",
                          "message": "The request has been successfully approved",
                          "date": "2026-08-18T11:00:00-05:00"
                        },
                        "request": {
                          "locale": "es_EC",
                          "payment": {
                            "reference": "ORDER-001",
                            "description": "Test payment",
                            "amount": {"currency": "USD", "total": 100}
                          }
                        },
                        "payment": [
                          {
                            "status": {
                              "status": "APPROVED",
                              "reason": "00",
                              "message": "Approved",
                              "date": "2026-08-18T11:00:00-05:00"
                            },
                            "internalReference": 100,
                            "reference": "ORDER-001",
                            "paymentMethod": "visa",
                            "paymentMethodName": "Visa",
                            "issuerName": "Test Bank",
                            "franchise": "PS_VS",
                            "authorization": "123456",
                            "receipt": "789012",
                            "refunded": false,
                            "amount": {
                              "from": {"currency": "USD", "total": 100},
                              "to": {"currency": "USD", "total": 100},
                              "factor": 1
                            }
                          }
                        ],
                        "subscription": null
                      }
                      """)));

      QuerySessionResponse response = client.querySession(42L);

      assertNotNull(response);
      assertEquals(42L, response.requestId());
      assertEquals("APPROVED", response.status().status());
      assertNotNull(response.payment());
      assertEquals(1, response.payment().size());
      assertEquals("APPROVED", response.payment().get(0).status().status());
      assertEquals(100L, response.payment().get(0).internalReference());
      assertEquals("visa", response.payment().get(0).paymentMethod());
    }

    @Test
    @DisplayName("returns PENDING status when session is not yet completed")
    void returnsPendingStatus() {
      wireMockServer.stubFor(
          post(urlEqualTo("/api/session/99"))
              .willReturn(
                  okJson(
                      """
                      {
                        "requestId": 99,
                        "status": {
                          "status": "PENDING",
                          "reason": "00",
                          "message": "The request is pending",
                          "date": "2026-08-18T10:30:00-05:00"
                        },
                        "request": {},
                        "payment": null,
                        "subscription": null
                      }
                      """)));

      QuerySessionResponse response = client.querySession(99L);

      assertNotNull(response);
      assertEquals("PENDING", response.status().status());
      assertNull(response.payment());
    }

    @Test
    @DisplayName("throws PlacetoPayClientException on 404 error")
    void throwsOn404() {
      wireMockServer.stubFor(
          post(urlEqualTo("/api/session/999"))
              .willReturn(
                  aResponse()
                      .withStatus(404)
                      .withBody(
                          "{\"status\":{\"status\":\"FAILED\",\"message\":\"Session not"
                              + " found\"}}")));

      PlacetoPayClientException ex =
          assertThrows(PlacetoPayClientException.class, () -> client.querySession(999L));
      assertEquals(404, ex.getStatusCode());
    }
  }

  @Nested
  @DisplayName("cancelSession()")
  class CancelSession {

    @Test
    @DisplayName("returns cancelled session status on success")
    void returnsCancelledStatus() {
      wireMockServer.stubFor(
          post(urlEqualTo("/api/session/42/cancel"))
              .willReturn(
                  okJson(
                      """
                      {
                        "status": {
                          "status": "OK",
                          "reason": "00",
                          "message": "The request has been processed successfully",
                          "date": "2026-08-18T12:00:00-05:00"
                        },
                        "session": {
                          "requestId": 42,
                          "status": {
                            "status": "REJECTED",
                            "reason": "MC",
                            "message": "The request has been cancelled by the merchant",
                            "date": "2026-08-18T12:00:00-05:00"
                          },
                          "request": {},
                          "payment": null,
                          "subscription": null
                        }
                      }
                      """)));

      CancelSessionResponse response = client.cancelSession(42L);

      assertNotNull(response);
      assertEquals("OK", response.status().status());
      assertNotNull(response.session());
      assertEquals("REJECTED", response.session().status().status());
      assertEquals(42L, response.session().requestId());
    }

    @Test
    @DisplayName("throws PlacetoPayClientException on 400 when session cannot be cancelled")
    void throwsOn400WhenCannotCancel() {
      wireMockServer.stubFor(
          post(urlEqualTo("/api/session/42/cancel"))
              .willReturn(
                  aResponse()
                      .withStatus(400)
                      .withBody(
                          "{\"status\":{\"status\":\"FAILED\",\"message\":\"Not allowed\"}}")));

      PlacetoPayClientException ex =
          assertThrows(PlacetoPayClientException.class, () -> client.cancelSession(42L));
      assertEquals(400, ex.getStatusCode());
    }

    @Test
    @DisplayName("throws PlacetoPayClientException on 404 when session not found")
    void throwsOn404WhenNotFound() {
      wireMockServer.stubFor(
          post(urlEqualTo("/api/session/999/cancel"))
              .willReturn(
                  aResponse()
                      .withStatus(404)
                      .withBody("{\"status\":{\"status\":\"FAILED\",\"message\":\"Not found\"}}")));

      PlacetoPayClientException ex =
          assertThrows(PlacetoPayClientException.class, () -> client.cancelSession(999L));
      assertEquals(404, ex.getStatusCode());
    }
  }
}
