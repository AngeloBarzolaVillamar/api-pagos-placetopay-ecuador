package com.placetopay.payments.application;

import static com.github.tomakehurst.wiremock.client.WireMock.okJson;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;
import static org.assertj.core.api.Assertions.assertThat;

import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.client.WireMock;
import com.placetopay.payments.infrastructure.persistence.PaymentAutopayRepository;
import com.placetopay.payments.infrastructure.persistence.PaymentSessionEntity;
import com.placetopay.payments.infrastructure.persistence.PaymentSessionRepository;
import com.placetopay.payments.infrastructure.persistence.PaymentTransactionRepository;
import com.placetopay.payments.infrastructure.persistence.TransactionActionRepository;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/**
 * Integration test for {@link ReconcileExpiredSessionsJob}.
 *
 * <p>Uses WireMock for PlacetoPay API stubbing and Testcontainers PostgreSQL for persistence.
 * Calls {@code reconcile()} directly instead of waiting for the cron trigger.
 */
@SpringBootTest
@ActiveProfiles("testcontainers")
@DisplayName("ReconcileExpiredSessionsJob — expired PENDING session reconciliation")
class ReconcileExpiredSessionsJobIntegrationTest {

  private static WireMockServer wireMockServer;

  @DynamicPropertySource
  static void configureWireMock(DynamicPropertyRegistry registry) {
    wireMockServer = new WireMockServer(wireMockConfig().dynamicPort());
    wireMockServer.start();
    registry.add("placetopay.base-url", () -> wireMockServer.baseUrl());
  }

  @Autowired private ReconcileExpiredSessionsJob reconcileJob;
  @Autowired private PaymentSessionRepository sessionRepository;
  @Autowired private PaymentAutopayRepository autopayRepository;
  @Autowired private PaymentTransactionRepository transactionRepository;
  @Autowired private TransactionActionRepository transactionActionRepository;

  @AfterAll
  static void stopWireMock() {
    if (wireMockServer != null) {
      wireMockServer.stop();
    }
  }

  @BeforeEach
  void setUp() {
    wireMockServer.resetAll();
    transactionActionRepository.deleteAll();
    transactionRepository.deleteAll();
    autopayRepository.deleteAll();
    sessionRepository.deleteAll();
  }

  /** Inserts a session entity directly into the DB for reconcile tests. */
  private PaymentSessionEntity insertSession(
      String reference,
      Long requestId,
      String status,
      OffsetDateTime expirationAt) {
    OffsetDateTime now = OffsetDateTime.now();
    PaymentSessionEntity entity =
        PaymentSessionEntity.builder()
            .id(UUID.randomUUID())
            .requestId(requestId)
            .merchantReference(reference)
            .sessionType("PAYMENT")
            .status(status)
            .description("Reconcile test session")
            .currency("USD")
            .amountTotal(new BigDecimal("100.00"))
            .allowPartial(false)
            .subscribe(false)
            .returnUrl("https://example.com/return")
            .ipAddress("127.0.0.1")
            .userAgent("TestAgent/1.0")
            .expirationAt(expirationAt)
            .rawRequest("{}")
            .createdAt(now)
            .updatedAt(now)
            .build();
    return sessionRepository.save(entity);
  }

  @Test
  @DisplayName("expired PENDING session with gateway APPROVED — updates to APPROVED")
  void reconcileExpiredPendingSessionGatewayApproved() {
    insertSession("RECON-001", 1001L, "PENDING", OffsetDateTime.now().minusMinutes(10));

    wireMockServer.stubFor(
        post(urlEqualTo("/api/session/1001"))
            .willReturn(
                okJson(
                    """
                    {
                      "requestId": 1001,
                      "status": {
                        "status": "APPROVED",
                        "reason": "00",
                        "message": "Approved",
                        "date": "2026-08-19T12:00:00-05:00"
                      },
                      "request": null,
                      "payment": [
                        {
                          "status": {"status": "APPROVED", "reason": "00", "message": "Approved", "date": "2026-08-19T12:00:00-05:00"},
                          "internalReference": 12345,
                          "reference": "RECON-001",
                          "paymentMethod": "visa",
                          "paymentMethodName": "Visa",
                          "issuerName": "Bank",
                          "franchise": "PS_VS",
                          "authorization": "AUTH123",
                          "receipt": "R001",
                          "refunded": false,
                          "amount": null
                        }
                      ],
                      "subscription": null
                    }
                    """)));

    reconcileJob.reconcile();

    var updated = sessionRepository.findByMerchantReference("RECON-001");
    assertThat(updated).isPresent();
    assertThat(updated.get().getStatus()).isEqualTo("APPROVED");
    assertThat(updated.get().getStatusReason()).isEqualTo("00");
    assertThat(updated.get().getStatusMessage()).isEqualTo("Approved");
  }

  @Test
  @DisplayName("expired PENDING session with gateway REJECTED — updates to REJECTED")
  void reconcileExpiredPendingSessionGatewayRejected() {
    insertSession("RECON-002", 1002L, "PENDING", OffsetDateTime.now().minusMinutes(10));

    wireMockServer.stubFor(
        post(urlEqualTo("/api/session/1002"))
            .willReturn(
                okJson(
                    """
                    {
                      "requestId": 1002,
                      "status": {
                        "status": "REJECTED",
                        "reason": "PC",
                        "message": "Payment rejected",
                        "date": "2026-08-19T12:00:00-05:00"
                      },
                      "request": null,
                      "payment": null,
                      "subscription": null
                    }
                    """)));

    reconcileJob.reconcile();

    var updated = sessionRepository.findByMerchantReference("RECON-002");
    assertThat(updated).isPresent();
    assertThat(updated.get().getStatus()).isEqualTo("REJECTED");
    assertThat(updated.get().getStatusReason()).isEqualTo("PC");
  }

  @Test
  @DisplayName("expired PENDING session with gateway still PENDING — marks as REJECTED")
  void reconcileExpiredPendingSessionGatewayStillPending() {
    insertSession("RECON-003", 1003L, "PENDING", OffsetDateTime.now().minusMinutes(10));

    wireMockServer.stubFor(
        post(urlEqualTo("/api/session/1003"))
            .willReturn(
                okJson(
                    """
                    {
                      "requestId": 1003,
                      "status": {
                        "status": "PENDING",
                        "reason": "00",
                        "message": "Awaiting payment",
                        "date": "2026-08-19T12:00:00-05:00"
                      },
                      "request": null,
                      "payment": null,
                      "subscription": null
                    }
                    """)));

    reconcileJob.reconcile();

    var updated = sessionRepository.findByMerchantReference("RECON-003");
    assertThat(updated).isPresent();
    assertThat(updated.get().getStatus()).isEqualTo("REJECTED");
    assertThat(updated.get().getStatusReason()).isEqualTo("EX");
    assertThat(updated.get().getStatusMessage()).contains("expired");
  }

  @Test
  @DisplayName("expired PENDING session with null requestId — marks as REJECTED")
  void reconcileExpiredPendingSessionNullRequestId() {
    insertSession("RECON-004", null, "PENDING", OffsetDateTime.now().minusMinutes(10));

    reconcileJob.reconcile();

    var updated = sessionRepository.findByMerchantReference("RECON-004");
    assertThat(updated).isPresent();
    assertThat(updated.get().getStatus()).isEqualTo("REJECTED");
    assertThat(updated.get().getStatusReason()).isEqualTo("EX");

    wireMockServer.verify(0, postRequestedFor(urlEqualTo("/api/session/null")));
  }

  @Test
  @DisplayName("non-expired PENDING session — not touched by reconcile")
  void reconcileNonExpiredPendingSessionNotTouched() {
    insertSession("RECON-005", 1005L, "PENDING", OffsetDateTime.now().plusMinutes(30));

    wireMockServer.stubFor(
        post(urlEqualTo("/api/session/1005"))
            .willReturn(
                okJson(
                    """
                    {
                      "requestId": 1005,
                      "status": {"status": "PENDING", "reason": "00", "message": "Awaiting", "date": "2026-08-19T12:00:00-05:00"},
                      "request": null, "payment": null, "subscription": null
                    }
                    """)));

    reconcileJob.reconcile();

    var unchanged = sessionRepository.findByMerchantReference("RECON-005");
    assertThat(unchanged).isPresent();
    assertThat(unchanged.get().getStatus()).isEqualTo("PENDING");

    wireMockServer.verify(0, postRequestedFor(urlEqualTo("/api/session/1005")));
  }

  @Test
  @DisplayName("expired APPROVED session — not touched by reconcile")
  void reconcileExpiredApprovedSessionNotTouched() {
    insertSession("RECON-006", 1006L, "APPROVED", OffsetDateTime.now().minusMinutes(10));

    reconcileJob.reconcile();

    var unchanged = sessionRepository.findByMerchantReference("RECON-006");
    assertThat(unchanged).isPresent();
    assertThat(unchanged.get().getStatus()).isEqualTo("APPROVED");

    wireMockServer.verify(0, postRequestedFor(urlEqualTo("/api/session/1006")));
  }

  @Test
  @DisplayName("multiple expired PENDING sessions — all reconciled in one run")
  void reconcileMultipleExpiredSessions() {
    insertSession("RECON-MULTI-001", 2001L, "PENDING", OffsetDateTime.now().minusMinutes(10));
    insertSession("RECON-MULTI-002", 2002L, "PENDING", OffsetDateTime.now().minusMinutes(20));

    wireMockServer.stubFor(
        post(urlEqualTo("/api/session/2001"))
            .willReturn(
                okJson(
                    """
                    {
                      "requestId": 2001,
                      "status": {"status": "APPROVED", "reason": "00", "message": "Approved", "date": "2026-08-19T12:00:00-05:00"},
                      "request": null, "payment": null, "subscription": null
                    }
                    """)));

    wireMockServer.stubFor(
        post(urlEqualTo("/api/session/2002"))
            .willReturn(
                okJson(
                    """
                    {
                      "requestId": 2002,
                      "status": {"status": "REJECTED", "reason": "PC", "message": "Rejected", "date": "2026-08-19T12:00:00-05:00"},
                      "request": null, "payment": null, "subscription": null
                    }
                    """)));

    reconcileJob.reconcile();

    var first = sessionRepository.findByMerchantReference("RECON-MULTI-001");
    assertThat(first).isPresent();
    assertThat(first.get().getStatus()).isEqualTo("APPROVED");

    var second = sessionRepository.findByMerchantReference("RECON-MULTI-002");
    assertThat(second).isPresent();
    assertThat(second.get().getStatus()).isEqualTo("REJECTED");
  }

  @Test
  @DisplayName("no expired PENDING sessions — reconcile completes without errors")
  void reconcileNoExpiredSessions() {
    insertSession("RECON-EMPTY", 3001L, "APPROVED", OffsetDateTime.now().minusMinutes(10));

    reconcileJob.reconcile();

    wireMockServer.verify(0, postRequestedFor(WireMock.urlPathMatching("/api/session/.*")));
  }

  @Test
  @DisplayName("expired PENDING session with gateway FAILED — updates to FAILED")
  void reconcileExpiredPendingSessionGatewayFailed() {
    insertSession("RECON-007", 1007L, "PENDING", OffsetDateTime.now().minusMinutes(10));

    wireMockServer.stubFor(
        post(urlEqualTo("/api/session/1007"))
            .willReturn(
                okJson(
                    """
                    {
                      "requestId": 1007,
                      "status": {
                        "status": "FAILED",
                        "reason": "SE",
                        "message": "System error",
                        "date": "2026-08-19T12:00:00-05:00"
                      },
                      "request": null,
                      "payment": null,
                      "subscription": null
                    }
                    """)));

    reconcileJob.reconcile();

    var updated = sessionRepository.findByMerchantReference("RECON-007");
    assertThat(updated).isPresent();
    assertThat(updated.get().getStatus()).isEqualTo("FAILED");
    assertThat(updated.get().getStatusReason()).isEqualTo("SE");
    assertThat(updated.get().getStatusMessage()).isEqualTo("System error");
  }

  @Test
  @DisplayName("expired PENDING session with gateway unrecognized status — marks as REJECTED")
  void reconcileExpiredPendingSessionGatewayUnrecognizedStatus() {
    insertSession("RECON-008", 1008L, "PENDING", OffsetDateTime.now().minusMinutes(10));

    wireMockServer.stubFor(
        post(urlEqualTo("/api/session/1008"))
            .willReturn(
                okJson(
                    """
                    {
                      "requestId": 1008,
                      "status": {
                        "status": "UNKNOWN_FUTURE_STATUS",
                        "reason": "XX",
                        "message": "Unrecognized",
                        "date": "2026-08-19T12:00:00-05:00"
                      },
                      "request": null,
                      "payment": null,
                      "subscription": null
                    }
                    """)));

    reconcileJob.reconcile();

    var updated = sessionRepository.findByMerchantReference("RECON-008");
    assertThat(updated).isPresent();
    assertThat(updated.get().getStatus()).isEqualTo("REJECTED");
    assertThat(updated.get().getStatusReason()).isEqualTo("EX");
    assertThat(updated.get().getStatusMessage()).contains("expired");
  }

  @Test
  @DisplayName("gateway error for one session — other sessions still reconciled")
  void reconcileGatewayErrorContinuesOthers() {
    insertSession("RECON-ERR-001", 4001L, "PENDING", OffsetDateTime.now().minusMinutes(10));
    insertSession("RECON-ERR-002", 4002L, "PENDING", OffsetDateTime.now().minusMinutes(10));

    wireMockServer.stubFor(
        post(urlEqualTo("/api/session/4001"))
            .willReturn(
                com.github.tomakehurst.wiremock.client.WireMock.aResponse()
                    .withStatus(500)
                    .withHeader("Content-Type", "application/json")
                    .withBody("{\"status\":{\"status\":\"FAILED\",\"reason\":\"500\",\"message\":\"Server error\"}}")));

    wireMockServer.stubFor(
        post(urlEqualTo("/api/session/4002"))
            .willReturn(
                okJson(
                    """
                    {
                      "requestId": 4002,
                      "status": {"status": "APPROVED", "reason": "00", "message": "Approved", "date": "2026-08-19T12:00:00-05:00"},
                      "request": null, "payment": null, "subscription": null
                    }
                    """)));

    reconcileJob.reconcile();

    var failedSession = sessionRepository.findByMerchantReference("RECON-ERR-001");
    assertThat(failedSession).isPresent();
    assertThat(failedSession.get().getStatus()).isEqualTo("PENDING");

    var successSession = sessionRepository.findByMerchantReference("RECON-ERR-002");
    assertThat(successSession).isPresent();
    assertThat(successSession.get().getStatus()).isEqualTo("APPROVED");
  }
}
