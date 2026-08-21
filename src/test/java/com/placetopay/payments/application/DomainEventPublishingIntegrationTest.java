package com.placetopay.payments.application;

import static com.github.tomakehurst.wiremock.client.WireMock.okJson;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.github.tomakehurst.wiremock.WireMockServer;
import com.placetopay.payments.application.command.CreateAutopaySessionCommand;
import com.placetopay.payments.application.command.CreatePaymentSessionCommand;
import com.placetopay.payments.application.dto.CreateAutopaySessionResult;
import com.placetopay.payments.application.dto.CreatePaymentSessionResult;
import com.placetopay.payments.domain.model.AutopayRecurringConfig;
import com.placetopay.payments.domain.model.Money;
import com.placetopay.payments.domain.model.SessionType;
import com.placetopay.payments.infrastructure.config.RabbitMqConfig;
import com.placetopay.payments.infrastructure.persistence.PaymentAutopayRepository;
import com.placetopay.payments.infrastructure.persistence.PaymentSessionEntity;
import com.placetopay.payments.infrastructure.persistence.PaymentSessionRepository;
import com.placetopay.payments.infrastructure.persistence.PaymentTransactionEntity;
import com.placetopay.payments.infrastructure.persistence.PaymentTransactionRepository;
import com.placetopay.payments.infrastructure.persistence.TransactionActionRepository;
import com.placetopay.payments.infrastructure.placetopay.dto.NotificationRequest;
import com.placetopay.payments.infrastructure.placetopay.dto.PlacetoPayStatus;
import com.placetopay.payments.test.InMemoryIdempotencyAdapter;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.HexFormat;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.RabbitMQContainer;
import org.testcontainers.utility.DockerImageName;

/**
 * Integration test verifying that domain events are published to RabbitMQ when
 * use case flows execute successfully.
 *
 * <p>Uses the {@code testcontainers-amqp} profile (RabbitMQ enabled), WireMock for
 * PlacetoPay API stubbing, and Testcontainers PostgreSQL for persistence.
 *
 * <p>Verifies the T-037 requirement: each event is published when the corresponding
 * business flow occurs.
 */
@SpringBootTest
@ActiveProfiles("testcontainers-amqp")
@DisplayName("Domain Event Publishing — use case flows → RabbitMQ events")
class DomainEventPublishingIntegrationTest {

  private static WireMockServer wireMockServer;
  private static RabbitMQContainer rabbitmq;

  private static final String TEST_SECRET_KEY = "test-secret-key-for-events";

  @DynamicPropertySource
  static void configureProperties(DynamicPropertyRegistry registry) {
    wireMockServer = new WireMockServer(wireMockConfig().dynamicPort());
    wireMockServer.start();
    registry.add("placetopay.base-url", () -> wireMockServer.baseUrl());
    registry.add("placetopay.autopay-base-url", () -> wireMockServer.baseUrl());
    registry.add("placetopay.secret-key", () -> TEST_SECRET_KEY);

    rabbitmq = new RabbitMQContainer(DockerImageName.parse("rabbitmq:3-management-alpine"));
    rabbitmq.start();
    registry.add("spring.rabbitmq.host", rabbitmq::getHost);
    registry.add("spring.rabbitmq.port", rabbitmq::getAmqpPort);
    registry.add("spring.rabbitmq.username", rabbitmq::getAdminUsername);
    registry.add("spring.rabbitmq.password", rabbitmq::getAdminPassword);
  }

  @Autowired private CreatePaymentSessionUseCase createPaymentSessionUseCase;
  @Autowired private CreateAutopaySessionUseCase createAutopaySessionUseCase;
  @Autowired private HandleNotificationUseCase handleNotificationUseCase;
  @Autowired private TransactionActionUseCase transactionActionUseCase;
  @Autowired private RabbitTemplate rabbitTemplate;
  @Autowired private PaymentSessionRepository sessionRepository;
  @Autowired private PaymentAutopayRepository autopayRepository;
  @Autowired private PaymentTransactionRepository transactionRepository;
  @Autowired private TransactionActionRepository transactionActionRepository;
  @Autowired private InMemoryIdempotencyAdapter idempotencyAdapter;

  @AfterAll
  static void tearDown() {
    if (wireMockServer != null && wireMockServer.isRunning()) {
      wireMockServer.stop();
    }
    if (rabbitmq != null && rabbitmq.isRunning()) {
      rabbitmq.stop();
    }
  }

  @BeforeEach
  void setUp() {
    purgeQueues();
    transactionActionRepository.deleteAll();
    transactionRepository.deleteAll();
    autopayRepository.deleteAll();
    sessionRepository.deleteAll();
    idempotencyAdapter.clear();
    wireMockServer.resetRequests();
  }

  private void purgeQueues() {
    rabbitTemplate.execute(
        channel -> {
          channel.queuePurge(RabbitMqConfig.QUEUE_PAYMENT);
          channel.queuePurge(RabbitMqConfig.QUEUE_SUBSCRIPTION);
          channel.queuePurge(RabbitMqConfig.QUEUE_AUTOPAY);
          channel.queuePurge(RabbitMqConfig.QUEUE_TRANSACTION);
          channel.queuePurge(RabbitMqConfig.QUEUE_ALL);
          return null;
        });
  }

  private Message waitForMessage(String queue, Duration timeout) {
    AtomicReference<Message> received = new AtomicReference<>();
    await()
        .atMost(timeout)
        .untilAsserted(
            () -> {
              Message msg = rabbitTemplate.receive(queue, 1000);
              assertThat(msg).as("Message should be received from queue: " + queue).isNotNull();
              received.set(msg);
            });
    return received.get();
  }

  private String bodyAsString(Message msg) {
    return new String(msg.getBody(), StandardCharsets.UTF_8);
  }

  private void stubCreateSession(String requestId, String processUrl) {
    wireMockServer.stubFor(
        com.github.tomakehurst.wiremock.client.WireMock.post(
                com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo("/api/session"))
            .willReturn(
                okJson(
                    """
                    {
                      "status": { "status": "OK", "reason": "00", "message": "Session created" },
                      "requestId": %s,
                      "processUrl": "%s"
                    }
                    """
                        .formatted(requestId, processUrl))));
  }

  private void stubCreateAutopaySession(String requestId, String processUrl) {
    wireMockServer.stubFor(
        com.github.tomakehurst.wiremock.client.WireMock.post(
                com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo("/autopay/session"))
            .willReturn(
                okJson(
                    """
                    {
                      "status": { "status": "OK", "reason": "00", "message": "Autopay session created" },
                      "requestId": %s,
                      "processUrl": "%s"
                    }
                    """
                        .formatted(requestId, processUrl))));
  }

  private void stubTransactionAction(String status, String internalRef) {
    wireMockServer.stubFor(
        com.github.tomakehurst.wiremock.client.WireMock.post(
                com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo("/api/transaction"))
            .willReturn(
                okJson(
                    """
                    {
                      "status": {"status": "%s", "reason": "00", "message": "Action completed", "date": "2026-08-20T12:00:00-05:00"},
                      "internalReference": %s,
                      "reference": "ORDER-TXN-EVENT",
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
                    """
                        .formatted(status, internalRef))));
  }

  private String computeSignature(long requestId, String status, String date) {
    String data = requestId + status + date + TEST_SECRET_KEY;
    try {
      byte[] digest =
          MessageDigest.getInstance("SHA-256").digest(data.getBytes(StandardCharsets.UTF_8));
      return "sha256:" + HexFormat.of().formatHex(digest);
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException("SHA-256 not available", e);
    }
  }

  private UUID insertSession(String reference, long requestId, String status) {
    OffsetDateTime now = OffsetDateTime.now();
    UUID id = UUID.randomUUID();
    PaymentSessionEntity entity =
        PaymentSessionEntity.builder()
            .id(id)
            .requestId(requestId)
            .merchantReference(reference)
            .sessionType("PAYMENT")
            .status(status)
            .processUrl("https://checkout-test.placetopay.ec/session/" + requestId + "/abc")
            .description("Test session")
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
    sessionRepository.save(entity);
    return id;
  }

  private void insertTransaction(UUID sessionId, long internalReference, String status) {
    OffsetDateTime now = OffsetDateTime.now();
    PaymentTransactionEntity txn =
        PaymentTransactionEntity.builder()
            .id(UUID.randomUUID())
            .paymentSessionId(sessionId)
            .internalReference(internalReference)
            .reference("ORDER-TXN-EVENT")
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
    transactionRepository.save(txn);
  }

  // ==================== PaymentApproved Event ====================

  @Test
  @DisplayName("Webhook with APPROVED status publishes PaymentApproved event to payment queue")
  void webhookApproved_publishesPaymentApprovedEvent() {
    UUID sessionId = insertSession("ORDER-EVT-001", 1001L, "PENDING");

    String status = "APPROVED";
    String date = "2026-08-20T10:00:00-05:00";
    String signature = computeSignature(1001L, status, date);

    NotificationRequest notification =
        new NotificationRequest(
            new PlacetoPayStatus(status, "00", "Approved", date),
            1001L,
            "ORDER-EVT-001",
            signature);

    handleNotificationUseCase.execute(notification, "{}");

    Message msg = waitForMessage(RabbitMqConfig.QUEUE_PAYMENT, Duration.ofSeconds(5));
    String body = bodyAsString(msg);
    assertThat(body).contains("PaymentApproved");
    assertThat(body).contains(sessionId.toString());
    assertThat(msg.getMessageProperties().getReceivedRoutingKey())
        .isEqualTo("payment.approved");
  }

  // ==================== PaymentRejected Event ====================

  @Test
  @DisplayName("Webhook with REJECTED status publishes PaymentRejected event to payment queue")
  void webhookRejected_publishesPaymentRejectedEvent() {
    UUID sessionId = insertSession("ORDER-EVT-002", 1002L, "PENDING");

    String status = "REJECTED";
    String date = "2026-08-20T11:00:00-05:00";
    String signature = computeSignature(1002L, status, date);

    NotificationRequest notification =
        new NotificationRequest(
            new PlacetoPayStatus(status, "MC", "Rejected by payer", date),
            1002L,
            "ORDER-EVT-002",
            signature);

    handleNotificationUseCase.execute(notification, "{}");

    Message msg = waitForMessage(RabbitMqConfig.QUEUE_PAYMENT, Duration.ofSeconds(5));
    String body = bodyAsString(msg);
    assertThat(body).contains("PaymentRejected");
    assertThat(body).contains(sessionId.toString());
    assertThat(msg.getMessageProperties().getReceivedRoutingKey())
        .isEqualTo("payment.rejected");
  }

  // ==================== SubscriptionCreated Event ====================

  @Test
  @DisplayName("Create payment session with subscribe=true publishes SubscriptionCreated event")
  void createSessionWithSubscribe_publishesSubscriptionCreatedEvent() {
    stubCreateSession("2001", "https://checkout-test.placetopay.ec/session/2001/abc");

    CreatePaymentSessionCommand command =
        new CreatePaymentSessionCommand(
            "ORDER-SUB-EVT-001",
            "USD",
            new BigDecimal("50.00"),
            "Subscription payment",
            false,
            true,
            null,
            null,
            "https://example.com/return",
            "https://example.com/cancel",
            "127.0.0.1",
            "TestAgent/1.0",
            "es_EC",
            SessionType.PAYMENT,
            null);

    CreatePaymentSessionResult result = createPaymentSessionUseCase.execute(command);
    assertThat(result.requestId()).isEqualTo(2001L);

    Message msg = waitForMessage(RabbitMqConfig.QUEUE_SUBSCRIPTION, Duration.ofSeconds(5));
    String body = bodyAsString(msg);
    assertThat(body).contains("SubscriptionCreated");
    assertThat(body).contains(result.id().toString());
    assertThat(msg.getMessageProperties().getReceivedRoutingKey())
        .isEqualTo("subscription.created");
  }

  @Test
  @DisplayName("Create payment session with subscribe=false does NOT publish SubscriptionCreated")
  void createSessionWithoutSubscribe_noSubscriptionEvent() {
    stubCreateSession("2002", "https://checkout-test.placetopay.ec/session/2002/abc");

    CreatePaymentSessionCommand command =
        new CreatePaymentSessionCommand(
            "ORDER-NOSUB-EVT-001",
            "USD",
            new BigDecimal("50.00"),
            "Regular payment",
            false,
            false,
            null,
            null,
            "https://example.com/return",
            "https://example.com/cancel",
            "127.0.0.1",
            "TestAgent/1.0",
            "es_EC",
            SessionType.PAYMENT,
            null);

    createPaymentSessionUseCase.execute(command);

    rabbitTemplate.execute(
        channel -> {
          long count = channel.messageCount(RabbitMqConfig.QUEUE_SUBSCRIPTION);
          assertThat(count).as("No subscription event should be published").isEqualTo(0);
          return null;
        });
  }

  // ==================== AutopayRegistered Event ====================

  @Test
  @DisplayName("Create autopay session publishes AutopayRegistered event to autopay queue")
  void createAutopaySession_publishesAutopayRegisteredEvent() {
    stubCreateAutopaySession("3001", "https://checkout-test.placetopay.ec/session/3001/xyz");

    AutopayRecurringConfig recurring =
        new AutopayRecurringConfig(
            "FIXED",
            "M",
            1,
            12,
            LocalDate.of(2026, 12, 1),
            LocalDate.of(2026, 12, 5),
            LocalDate.of(2027, 11, 26),
            "https://example.com/notification");

    CreateAutopaySessionCommand command =
        new CreateAutopaySessionCommand(
            "AUTO-EVT-001",
            "Monthly autopay",
            "CREATE",
            null,
            recurring,
            new Money("USD", new BigDecimal("25.00")),
            "https://example.com/return",
            "https://example.com/cancel",
            "127.0.0.1",
            "TestAgent/1.0",
            "es_EC");

    CreateAutopaySessionResult result = createAutopaySessionUseCase.execute(command);
    assertThat(result.requestId()).isEqualTo(3001L);

    Message msg = waitForMessage(RabbitMqConfig.QUEUE_AUTOPAY, Duration.ofSeconds(5));
    String body = bodyAsString(msg);
    assertThat(body).contains("AutopayRegistered");
    assertThat(msg.getMessageProperties().getReceivedRoutingKey())
        .isEqualTo("autopay.registered");
  }

  // ==================== TransactionReversed Event ====================

  @Test
  @DisplayName("Transaction reverse action publishes TransactionReversed event to transaction queue")
  void transactionReverse_publishesTransactionReversedEvent() {
    UUID sessionId = insertSession("ORDER-TXN-EVT-001", 4001L, "APPROVED");
    insertTransaction(sessionId, 5001L, "APPROVED");

    stubTransactionAction("APPROVED", "5001");

    transactionActionUseCase.execute(5001L, "reverse", null, null);

    Message msg = waitForMessage(RabbitMqConfig.QUEUE_TRANSACTION, Duration.ofSeconds(5));
    String body = bodyAsString(msg);
    assertThat(body).contains("TransactionReversed");
    assertThat(body).contains("5001");
    assertThat(msg.getMessageProperties().getReceivedRoutingKey())
        .isEqualTo("transaction.reversed");
  }

  // ==================== RefundProcessed Event ====================

  @Test
  @DisplayName("Transaction checkout action publishes RefundProcessed event to catch-all queue")
  void transactionCheckout_publishesRefundProcessedEvent() {
    UUID sessionId = insertSession("ORDER-TXN-EVT-002", 4002L, "APPROVED");
    insertTransaction(sessionId, 5002L, "APPROVED");

    stubTransactionAction("APPROVED", "5002");

    transactionActionUseCase.execute(5002L, "checkout", "USD", new BigDecimal("100.00"));

    // RefundProcessed routing key is refund.processed, which doesn't match transaction.#
    // It is delivered to the catch-all queue (#)
    Message msg = waitForMessage(RabbitMqConfig.QUEUE_ALL, Duration.ofSeconds(5));
    String body = bodyAsString(msg);
    assertThat(body).contains("RefundProcessed");
    assertThat(body).contains("5002");
    assertThat(msg.getMessageProperties().getReceivedRoutingKey()).isEqualTo("refund.processed");
  }

  // ==================== Catch-all queue ====================

  @Test
  @DisplayName("All published events are also delivered to the catch-all queue")
  void allEventsDeliveredToCatchAllQueue() {
    stubCreateSession("6001", "https://checkout-test.placetopay.ec/session/6001/all");

    CreatePaymentSessionCommand command =
        new CreatePaymentSessionCommand(
            "ORDER-ALL-EVT-001",
            "USD",
            new BigDecimal("50.00"),
            "Subscription for catch-all test",
            false,
            true,
            null,
            null,
            "https://example.com/return",
            "https://example.com/cancel",
            "127.0.0.1",
            "TestAgent/1.0",
            "es_EC",
            SessionType.PAYMENT,
            null);

    createPaymentSessionUseCase.execute(command);

    Message msg = waitForMessage(RabbitMqConfig.QUEUE_ALL, Duration.ofSeconds(5));
    String body = bodyAsString(msg);
    assertThat(body).contains("SubscriptionCreated");
  }

  // ==================== No event on same status ====================

  @Test
  @DisplayName("Webhook with same status does NOT publish a duplicate event")
  void webhookSameStatus_noEventPublished() {
    insertSession("ORDER-EVT-NOCHANGE", 1003L, "APPROVED");

    String status = "APPROVED";
    String date = "2026-08-20T12:00:00-05:00";
    String signature = computeSignature(1003L, status, date);

    NotificationRequest notification =
        new NotificationRequest(
            new PlacetoPayStatus(status, "00", "Already approved", date),
            1003L,
            "ORDER-EVT-NOCHANGE",
            signature);

    handleNotificationUseCase.execute(notification, "{}");

    rabbitTemplate.execute(
        channel -> {
          long count = channel.messageCount(RabbitMqConfig.QUEUE_PAYMENT);
          assertThat(count).as("No event should be published for same status").isEqualTo(0);
          return null;
        });
  }
}
