package com.placetopay.payments.infrastructure.config;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import java.time.Duration;
import org.springframework.stereotype.Component;

/**
 * Centralized custom metrics for payment operations.
 *
 * <p>Provides pre-defined counters and timers for key business operations:
 * <ul>
 *   <li>{@code payments.sessions.created} — counter tagged by {@code type} (PAYMENT, SUBSCRIPTION, AUTOPAY)
 *   <li>{@code payments.session.creation.duration} — timer for session creation latency
 *   <li>{@code payments.collect.withToken} — counter tagged by {@code status} (APPROVED, FAILED)
 *   <li>{@code payments.autopay.sessions.created} — counter for autopay session creation
 *   <li>{@code payments.transactions.actions} — counter tagged by {@code action} and {@code status}
 *   <li>{@code payments.webhook.notifications} — counter tagged by {@code status} (approved, rejected, invalid, unknown)
 * </ul>
 *
 * <p>All metrics are exposed via the {@code /actuator/prometheus} endpoint for scraping by Prometheus.
 */
@Component
public class PaymentMetrics {

  private final MeterRegistry meterRegistry;

  public PaymentMetrics(MeterRegistry meterRegistry) {
    this.meterRegistry = meterRegistry;
  }

  /**
   * Records a payment session creation.
   *
   * @param sessionType the session type (PAYMENT, SUBSCRIPTION, AUTOPAY)
   */
  public void recordSessionCreated(String sessionType) {
    Counter.builder("payments.sessions.created")
        .description("Total payment sessions created by type")
        .tag("type", sessionType)
        .register(meterRegistry)
        .increment();
  }

  /**
   * Records the duration of a session creation operation.
   *
   * @param sessionType the session type (PAYMENT, SUBSCRIPTION, AUTOPAY)
   * @param duration the time taken to create the session
   */
  public void recordSessionCreationDuration(String sessionType, Duration duration) {
    Timer.builder("payments.session.creation.duration")
        .description("Duration of payment session creation by type")
        .tag("type", sessionType)
        .register(meterRegistry)
        .record(duration);
  }

  /**
   * Records a collect-with-token operation.
   *
   * @param status the gateway response status (APPROVED, FAILED, etc.)
   */
  public void recordCollectWithToken(String status) {
    Counter.builder("payments.collect.withToken")
        .description("Total collect-with-token operations by gateway status")
        .tag("status", status)
        .register(meterRegistry)
        .increment();
  }

  /**
   * Records an autopay session creation.
   */
  public void recordAutopaySessionCreated() {
    Counter.builder("payments.autopay.sessions.created")
        .description("Total autopay sessions created")
        .register(meterRegistry)
        .increment();
  }

  /**
   * Records a transaction action operation.
   *
   * @param action the action performed (reverse, checkout, reauthorization, confirm, cancel)
   * @param status the gateway response status (APPROVED, FAILED, etc.)
   */
  public void recordTransactionAction(String action, String status) {
    Counter.builder("payments.transactions.actions")
        .description("Total transaction actions by action type and status")
        .tag("action", action)
        .tag("status", status)
        .register(meterRegistry)
        .increment();
  }

  /**
   * Records a webhook notification processing.
   *
   * @param status the notification status (approved, rejected, invalid, unknown)
   */
  public void recordWebhookNotification(String status) {
    Counter.builder("payments.webhook.notifications")
        .description("Total webhook notifications processed by status")
        .tag("status", status)
        .register(meterRegistry)
        .increment();
  }
}
