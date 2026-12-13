package com.placetopay.payments.infrastructure.config;

import com.placetopay.payments.domain.gateway.EventPublisherPort;
import com.placetopay.payments.infrastructure.events.RabbitMqEventPublisherAdapter;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * RabbitMQ topology configuration for domain events.
 *
 * <p>Defines a topic exchange {@code payments.events} with queues organized
 * by aggregate type. Routing keys follow the pattern {@code <aggregate>.<event>},
 * e.g. {@code payment.approved}, {@code subscription.created},
 * {@code autopay.registered}, {@code transaction.reversed}.
 *
 * <p>Queues:
 * <ul>
 *   <li>{@code payments.events.payment} — bound with routing key {@code payment.#}
 *   <li>{@code payments.events.subscription} — bound with routing key {@code subscription.#}
 *   <li>{@code payments.events.autopay} — bound with routing key {@code autopay.#}
 *   <li>{@code payments.events.transaction} — bound with routing key {@code transaction.#}
 *   <li>{@code payments.events.all} — bound with routing key {@code #} (catch-all)
 * </ul>
 *
 * <p>All queues are durable and non-auto-deleted to survive broker restarts.
 */
@Configuration
@ConditionalOnProperty(
    name = "events.rabbitmq.enabled",
    havingValue = "true",
    matchIfMissing = true)
public class RabbitMqConfig {

  /** Exchange name for all payment domain events. */
  public static final String EXCHANGE_NAME = "payments.events";

  /** Queue for payment aggregate events (payment.#). */
  public static final String QUEUE_PAYMENT = "payments.events.payment";

  /** Queue for subscription aggregate events (subscription.#). */
  public static final String QUEUE_SUBSCRIPTION = "payments.events.subscription";

  /** Queue for autopay aggregate events (autopay.#). */
  public static final String QUEUE_AUTOPAY = "payments.events.autopay";

  /** Queue for transaction aggregate events (transaction.#). */
  public static final String QUEUE_TRANSACTION = "payments.events.transaction";

  /** Catch-all queue for all domain events (#). */
  public static final String QUEUE_ALL = "payments.events.all";

  /** Routing key prefix for payment events. */
  public static final String ROUTING_KEY_PAYMENT = "payment.#";

  /** Routing key prefix for subscription events. */
  public static final String ROUTING_KEY_SUBSCRIPTION = "subscription.#";

  /** Routing key prefix for autopay events. */
  public static final String ROUTING_KEY_AUTOPAY = "autopay.#";

  /** Routing key prefix for transaction events. */
  public static final String ROUTING_KEY_TRANSACTION = "transaction.#";

  /** Catch-all routing key. */
  public static final String ROUTING_KEY_ALL = "#";

  /**
   * Topic exchange for domain events.
   *
   * @return the configured topic exchange
   */
  @Bean
  public TopicExchange paymentsEventsExchange() {
    return new TopicExchange(EXCHANGE_NAME, true, false);
  }

  /**
   * Durable queue for payment aggregate events.
   *
   * @return the payment events queue
   */
  @Bean
  public Queue paymentEventsQueue() {
    return QueueBuilder.durable(QUEUE_PAYMENT).build();
  }

  /**
   * Durable queue for subscription aggregate events.
   *
   * @return the subscription events queue
   */
  @Bean
  public Queue subscriptionEventsQueue() {
    return QueueBuilder.durable(QUEUE_SUBSCRIPTION).build();
  }

  /**
   * Durable queue for autopay aggregate events.
   *
   * @return the autopay events queue
   */
  @Bean
  public Queue autopayEventsQueue() {
    return QueueBuilder.durable(QUEUE_AUTOPAY).build();
  }

  /**
   * Durable queue for transaction aggregate events.
   *
   * @return the transaction events queue
   */
  @Bean
  public Queue transactionEventsQueue() {
    return QueueBuilder.durable(QUEUE_TRANSACTION).build();
  }

  /**
   * Durable catch-all queue for all domain events.
   *
   * @return the all-events queue
   */
  @Bean
  public Queue allEventsQueue() {
    return QueueBuilder.durable(QUEUE_ALL).build();
  }

  /**
   * Binds the payment queue to the exchange with routing key {@code payment.#}.
   *
   * @return the binding
   */
  @Bean
  public Binding paymentBinding() {
    return BindingBuilder.bind(paymentEventsQueue())
        .to(paymentsEventsExchange())
        .with(ROUTING_KEY_PAYMENT);
  }

  /**
   * Binds the subscription queue to the exchange with routing key {@code subscription.#}.
   *
   * @return the binding
   */
  @Bean
  public Binding subscriptionBinding() {
    return BindingBuilder.bind(subscriptionEventsQueue())
        .to(paymentsEventsExchange())
        .with(ROUTING_KEY_SUBSCRIPTION);
  }

  /**
   * Binds the autopay queue to the exchange with routing key {@code autopay.#}.
   *
   * @return the binding
   */
  @Bean
  public Binding autopayBinding() {
    return BindingBuilder.bind(autopayEventsQueue())
        .to(paymentsEventsExchange())
        .with(ROUTING_KEY_AUTOPAY);
  }

  /**
   * Binds the transaction queue to the exchange with routing key {@code transaction.#}.
   *
   * @return the binding
   */
  @Bean
  public Binding transactionBinding() {
    return BindingBuilder.bind(transactionEventsQueue())
        .to(paymentsEventsExchange())
        .with(ROUTING_KEY_TRANSACTION);
  }

  /**
   * Binds the catch-all queue to the exchange with routing key {@code #}.
   *
   * @return the binding
   */
  @Bean
  public Binding allEventsBinding() {
    return BindingBuilder.bind(allEventsQueue()).to(paymentsEventsExchange()).with(ROUTING_KEY_ALL);
  }

  /**
   * JSON message converter for serializing/deserializing domain events.
   *
   * <p>Uses Jackson to convert event objects to JSON and vice versa, enabling
   * language-agnostic consumption by downstream services.
   *
   * @return the Jackson message converter
   */
  @Bean
  public MessageConverter jsonMessageConverter() {
    return new Jackson2JsonMessageConverter();
  }

  /**
   * Configures the RabbitTemplate with the JSON message converter.
   *
   * @param connectionFactory the RabbitMQ connection factory
   * @param messageConverter the JSON message converter
   * @return the configured RabbitTemplate
   */
  @Bean
  public RabbitTemplate rabbitTemplate(
      ConnectionFactory connectionFactory, MessageConverter messageConverter) {
    RabbitTemplate template = new RabbitTemplate(connectionFactory);
    template.setMessageConverter(messageConverter);
    return template;
  }

  /**
   * Creates the RabbitMQ implementation of {@link EventPublisherPort}.
   *
   * <p>This bean is created when {@code events.rabbitmq.enabled} is {@code true}
   * or missing (default enabled, per DEC-044). In test profiles where the
   * property is set to {@code false}, this bean is absent and no event
   * publishing occurs.
   *
   * @param rabbitTemplate the RabbitTemplate for sending messages
   * @return the EventPublisherPort implementation
   */
  @Bean
  public EventPublisherPort eventPublisherPort(RabbitTemplate rabbitTemplate) {
    return new RabbitMqEventPublisherAdapter(rabbitTemplate);
  }
}
