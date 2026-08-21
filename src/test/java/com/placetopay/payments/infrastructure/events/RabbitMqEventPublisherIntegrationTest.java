package com.placetopay.payments.infrastructure.events;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.placetopay.payments.domain.gateway.EventPublisherPort;
import com.placetopay.payments.domain.model.DomainEvent;
import com.placetopay.payments.infrastructure.config.RabbitMqConfig;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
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
 * Integration test for {@link RabbitMqEventPublisherAdapter} using Testcontainers RabbitMQ.
 *
 * <p>Verifies that domain events are published to the correct exchange with the
 * correct routing key, and that they can be consumed from the appropriate queues.
 *
 * <p>Uses a real RabbitMQ broker via Testcontainers — no mocks. The test profile
 * {@code testcontainers-amqp} keeps RabbitMQ autoconfiguration enabled (unlike
 * the default testcontainers profile which excludes it).
 */
@SpringBootTest
@ActiveProfiles("testcontainers-amqp")
@DisplayName("RabbitMqEventPublisherAdapter — Testcontainers RabbitMQ integration")
class RabbitMqEventPublisherIntegrationTest {

  private static RabbitMQContainer rabbitmq;

  @DynamicPropertySource
  static void configureRabbitMq(DynamicPropertyRegistry registry) {
    rabbitmq = new RabbitMQContainer(DockerImageName.parse("rabbitmq:3-management-alpine"));
    rabbitmq.start();
    registry.add("spring.rabbitmq.host", rabbitmq::getHost);
    registry.add("spring.rabbitmq.port", rabbitmq::getAmqpPort);
    registry.add("spring.rabbitmq.username", rabbitmq::getAdminUsername);
    registry.add("spring.rabbitmq.password", rabbitmq::getAdminPassword);
  }

  @Autowired private EventPublisherPort eventPublisher;
  @Autowired private RabbitTemplate rabbitTemplate;

  @AfterAll
  static void tearDown() {
    if (rabbitmq != null && rabbitmq.isRunning()) {
      rabbitmq.stop();
    }
  }

  @BeforeEach
  void purgeQueues() {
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

  @Test
  @DisplayName("Payment event published and consumed from payment queue")
  void publishPaymentEvent_consumedFromPaymentQueue() {
    UUID aggregateId = UUID.randomUUID();
    DomainEvent event =
        DomainEvent.create(
            "PaymentApproved",
            aggregateId,
            "PaymentSession",
            "{\"reference\":\"ORDER-001\",\"amount\":100.00,\"currency\":\"USD\"}");

    eventPublisher.publish(event);

    AtomicReference<Message> received = new AtomicReference<>();
    await()
        .atMost(Duration.ofSeconds(5))
        .untilAsserted(
            () -> {
              Message msg = rabbitTemplate.receive(RabbitMqConfig.QUEUE_PAYMENT, 2000);
              assertThat(msg).as("Message should be received from payment queue").isNotNull();
              received.set(msg);
            });

    String body = new String(received.get().getBody(), StandardCharsets.UTF_8);
    assertThat(body).contains("PaymentApproved");
    assertThat(body).contains(aggregateId.toString());
    assertThat(received.get().getMessageProperties().getReceivedRoutingKey())
        .isEqualTo("payment.approved");
  }

  @Test
  @DisplayName("Subscription event published and consumed from subscription queue")
  void publishSubscriptionEvent_consumedFromSubscriptionQueue() {
    UUID aggregateId = UUID.randomUUID();
    DomainEvent event =
        DomainEvent.create(
            "SubscriptionCreated",
            aggregateId,
            "PaymentSession",
            "{\"reference\":\"SUB-001\"}");

    eventPublisher.publish(event);

    AtomicReference<Message> received = new AtomicReference<>();
    await()
        .atMost(Duration.ofSeconds(5))
        .untilAsserted(
            () -> {
              Message msg = rabbitTemplate.receive(RabbitMqConfig.QUEUE_SUBSCRIPTION, 2000);
              assertThat(msg).as("Message should be received from subscription queue").isNotNull();
              received.set(msg);
            });

    String body = new String(received.get().getBody(), StandardCharsets.UTF_8);
    assertThat(body).contains("SubscriptionCreated");
    assertThat(received.get().getMessageProperties().getReceivedRoutingKey())
        .isEqualTo("subscription.created");
  }

  @Test
  @DisplayName("Autopay event published and consumed from autopay queue")
  void publishAutopayEvent_consumedFromAutopayQueue() {
    UUID aggregateId = UUID.randomUUID();
    DomainEvent event =
        DomainEvent.create(
            "AutopayRegistered", aggregateId, "Autopay", "{\"reference\":\"AUTO-001\"}");

    eventPublisher.publish(event);

    AtomicReference<Message> received = new AtomicReference<>();
    await()
        .atMost(Duration.ofSeconds(5))
        .untilAsserted(
            () -> {
              Message msg = rabbitTemplate.receive(RabbitMqConfig.QUEUE_AUTOPAY, 2000);
              assertThat(msg).as("Message should be received from autopay queue").isNotNull();
              received.set(msg);
            });

    String body = new String(received.get().getBody(), StandardCharsets.UTF_8);
    assertThat(body).contains("AutopayRegistered");
    assertThat(received.get().getMessageProperties().getReceivedRoutingKey())
        .isEqualTo("autopay.registered");
  }

  @Test
  @DisplayName("Transaction event published and consumed from transaction queue")
  void publishTransactionEvent_consumedFromTransactionQueue() {
    UUID aggregateId = UUID.randomUUID();
    DomainEvent event =
        DomainEvent.create(
            "TransactionReversed",
            aggregateId,
            "Transaction",
            "{\"internalReference\":123456}");

    eventPublisher.publish(event);

    AtomicReference<Message> received = new AtomicReference<>();
    await()
        .atMost(Duration.ofSeconds(5))
        .untilAsserted(
            () -> {
              Message msg = rabbitTemplate.receive(RabbitMqConfig.QUEUE_TRANSACTION, 2000);
              assertThat(msg).as("Message should be received from transaction queue").isNotNull();
              received.set(msg);
            });

    String body = new String(received.get().getBody(), StandardCharsets.UTF_8);
    assertThat(body).contains("TransactionReversed");
    assertThat(received.get().getMessageProperties().getReceivedRoutingKey())
        .isEqualTo("transaction.reversed");
  }

  @Test
  @DisplayName("All events are also delivered to the catch-all queue")
  void publishEvent_alsoDeliveredToAllQueue() {
    UUID aggregateId = UUID.randomUUID();
    DomainEvent event =
        DomainEvent.create(
            "PaymentRejected", aggregateId, "PaymentSession", "{\"reason\":\"PC\"}");

    eventPublisher.publish(event);

    AtomicReference<Message> received = new AtomicReference<>();
    await()
        .atMost(Duration.ofSeconds(5))
        .untilAsserted(
            () -> {
              Message msg = rabbitTemplate.receive(RabbitMqConfig.QUEUE_ALL, 2000);
              assertThat(msg).as("Message should be received from all-events queue").isNotNull();
              received.set(msg);
            });

    String body = new String(received.get().getBody(), StandardCharsets.UTF_8);
    assertThat(body).contains("PaymentRejected");
    assertThat(body).contains(aggregateId.toString());
  }

  @Test
  @DisplayName("Routing key derivation converts PascalCase to dot.notation")
  void deriveRoutingKey_pascalCaseToDotNotation() {
    assertThat(RabbitMqEventPublisherAdapter.deriveRoutingKey("PaymentApproved", "PaymentSession"))
        .isEqualTo("payment.approved");
    assertThat(RabbitMqEventPublisherAdapter.deriveRoutingKey("PaymentRejected", "PaymentSession"))
        .isEqualTo("payment.rejected");
    assertThat(
            RabbitMqEventPublisherAdapter.deriveRoutingKey("SubscriptionCreated", "PaymentSession"))
        .isEqualTo("subscription.created");
    assertThat(
            RabbitMqEventPublisherAdapter.deriveRoutingKey("AutopayRegistered", "Autopay"))
        .isEqualTo("autopay.registered");
    assertThat(
            RabbitMqEventPublisherAdapter.deriveRoutingKey("TransactionReversed", "Transaction"))
        .isEqualTo("transaction.reversed");
    assertThat(RabbitMqEventPublisherAdapter.deriveRoutingKey("RefundProcessed", "Transaction"))
        .isEqualTo("refund.processed");
  }

  @Test
  @DisplayName("Publishing null event throws NullPointerException")
  void publishNullEvent_throwsNullPointerException() {
    NullPointerException thrown =
        org.junit.jupiter.api.Assertions.assertThrows(
            NullPointerException.class, () -> eventPublisher.publish(null));
    assertThat(thrown.getMessage()).contains("event must not be null");
  }

  @Test
  @DisplayName("Multiple events published sequentially are all consumed")
  void publishMultipleEvents_allConsumed() {
    UUID id1 = UUID.randomUUID();
    UUID id2 = UUID.randomUUID();

    DomainEvent event1 =
        DomainEvent.create("PaymentApproved", id1, "PaymentSession", "{\"order\":1}");
    DomainEvent event2 =
        DomainEvent.create("PaymentRejected", id2, "PaymentSession", "{\"order\":2}");

    eventPublisher.publish(event1);
    eventPublisher.publish(event2);

    AtomicReference<Message> msg1 = new AtomicReference<>();
    AtomicReference<Message> msg2 = new AtomicReference<>();

    await()
        .atMost(Duration.ofSeconds(5))
        .untilAsserted(
            () -> {
              Message m1 = rabbitTemplate.receive(RabbitMqConfig.QUEUE_PAYMENT, 1000);
              Message m2 = rabbitTemplate.receive(RabbitMqConfig.QUEUE_PAYMENT, 1000);
              assertThat(m1).as("First message should be received").isNotNull();
              assertThat(m2).as("Second message should be received").isNotNull();
              msg1.set(m1);
              msg2.set(m2);
            });

    String body1 = new String(msg1.get().getBody(), StandardCharsets.UTF_8);
    String body2 = new String(msg2.get().getBody(), StandardCharsets.UTF_8);
    assertThat(body1).contains("PaymentApproved");
    assertThat(body2).contains("PaymentRejected");
  }
}
