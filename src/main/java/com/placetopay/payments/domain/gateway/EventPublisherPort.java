package com.placetopay.payments.domain.gateway;

import com.placetopay.payments.domain.model.DomainEvent;

/**
 * Domain port for publishing domain events to an external message broker.
 *
 * <p>Defined in the domain layer so use cases depend on this abstraction,
 * not on the concrete RabbitMQ implementation in infrastructure.
 *
 * <p>Implementations must ensure at-least-once delivery semantics. Consumers
 * should be idempotent based on {@link DomainEvent#eventId()}.
 */
public interface EventPublisherPort {

  /**
   * Publishes a domain event to the message broker.
   *
   * <p>The routing key is derived from the event type (e.g. "PaymentApproved"
   * becomes "payment.approved"). The event is serialized as JSON.
   *
   * @param event the domain event to publish
   * @throws NullPointerException if event is null
   * @throws EventPublishException if the broker rejects the message or is unreachable
   */
  void publish(DomainEvent event);
}
