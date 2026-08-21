package com.placetopay.payments.test;

import com.placetopay.payments.domain.gateway.EventPublisherPort;
import com.placetopay.payments.domain.model.DomainEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/**
 * No-operation implementation of {@link EventPublisherPort} for test profiles that
 * exclude RabbitMQ autoconfiguration ({@code test} and {@code testcontainers}).
 *
 * <p>Logs published events without sending them to a broker, allowing use cases
 * that depend on {@code EventPublisherPort} to work in tests without RabbitMQ.
 *
 * <p>The {@code testcontainers-amqp} profile uses the real {@code
 * RabbitMqEventPublisherAdapter} instead.
 */
@Component
@Profile({"test", "testcontainers"})
public class NoOpEventPublisher implements EventPublisherPort {

  private static final Logger log = LoggerFactory.getLogger(NoOpEventPublisher.class);

  @Override
  public void publish(DomainEvent event) {
    if (event == null) {
      throw new NullPointerException("event must not be null");
    }
    log.debug(
        "NoOp event publish (RabbitMQ disabled): type={}, eventId={}, aggregateId={}",
        event.eventType(),
        event.eventId(),
        event.aggregateId());
  }
}
