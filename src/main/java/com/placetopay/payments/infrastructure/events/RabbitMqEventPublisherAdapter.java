package com.placetopay.payments.infrastructure.events;

import com.placetopay.payments.domain.gateway.EventPublishException;
import com.placetopay.payments.domain.gateway.EventPublisherPort;
import com.placetopay.payments.domain.model.DomainEvent;
import com.placetopay.payments.infrastructure.config.RabbitMqConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

/**
 * RabbitMQ implementation of {@link EventPublisherPort}.
 *
 * <p>Publishes {@link DomainEvent} instances to the {@code payments.events}
 * topic exchange. The routing key is derived from the event type by converting
 * PascalCase to dot.notation (e.g. "PaymentApproved" → "payment.approved").
 *
 * <p>Events are serialized as JSON via the configured {@link
 * org.springframework.amqp.support.converter.MessageConverter}.
 *
 * <p>This bean is created conditionally by {@link
 * com.placetopay.payments.infrastructure.config.RabbitMqConfig} when
 * {@code events.rabbitmq.enabled} is {@code true} or missing (DEC-044).
 */
public class RabbitMqEventPublisherAdapter implements EventPublisherPort {

  private static final Logger log = LoggerFactory.getLogger(RabbitMqEventPublisherAdapter.class);

  private final RabbitTemplate rabbitTemplate;

  /**
   * @param rabbitTemplate the RabbitTemplate configured with JSON message converter
   */
  public RabbitMqEventPublisherAdapter(RabbitTemplate rabbitTemplate) {
    this.rabbitTemplate = rabbitTemplate;
  }

  @Override
  public void publish(DomainEvent event) {
    if (event == null) {
      throw new NullPointerException("event must not be null");
    }

    String routingKey = deriveRoutingKey(event.eventType(), event.aggregateType());

    try {
      rabbitTemplate.convertAndSend(RabbitMqConfig.EXCHANGE_NAME, routingKey, event);
      log.info(
          "Domain event published: type={}, eventId={}, aggregateId={}, routingKey={}",
          event.eventType(),
          event.eventId(),
          event.aggregateId(),
          routingKey);
    } catch (AmqpException e) {
      log.error(
          "Failed to publish domain event: type={}, eventId={}, error={}",
          event.eventType(),
          event.eventId(),
          e.getMessage());
      throw new EventPublishException(
          "Failed to publish event " + event.eventType() + ": " + e.getMessage(), e);
    }
  }

  /**
   * Derives the RabbitMQ routing key from the event type (PascalCase).
   *
   * <p>Converts PascalCase to dot.notation by splitting on uppercase boundaries.
   * For example, "PaymentApproved" → "payment.approved",
   * "SubscriptionCreated" → "subscription.created",
   * "TransactionReversed" → "transaction.reversed".
   *
   * <p>The aggregate type parameter is reserved for future use (e.g. custom
   * routing based on aggregate boundaries). Currently the routing key is
   * derived solely from the event type.
   *
   * @param eventType the event type string (PascalCase)
   * @param aggregateType the aggregate type string (PascalCase, reserved for future use)
   * @return the routing key in dot.notation
   */
  static String deriveRoutingKey(String eventType, String aggregateType) {
    if (eventType == null || eventType.isBlank()) {
      return "event.unknown";
    }
    StringBuilder sb = new StringBuilder();
    for (int i = 0; i < eventType.length(); i++) {
      char c = eventType.charAt(i);
      if (i > 0 && Character.isUpperCase(c)) {
        sb.append('.');
      }
      sb.append(Character.toLowerCase(c));
    }
    return sb.toString();
  }
}
