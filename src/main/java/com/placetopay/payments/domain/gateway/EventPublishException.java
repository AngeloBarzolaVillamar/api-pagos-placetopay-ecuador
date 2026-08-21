package com.placetopay.payments.domain.gateway;

/**
 * Exception thrown when a domain event cannot be published to the message broker.
 *
 * <p>This is a runtime exception to avoid cluttering use case signatures with
 * checked exceptions. The event publishing is best-effort: if the broker is
 * unreachable, the event is logged and the exception propagates.
 */
public class EventPublishException extends RuntimeException {

  /**
   * Constructs a new EventPublishException with the specified detail message.
   *
   * @param message the detail message
   */
  public EventPublishException(String message) {
    super(message);
  }

  /**
   * Constructs a new EventPublishException with the specified detail message and cause.
   *
   * @param message the detail message
   * @param cause the underlying cause
   */
  public EventPublishException(String message, Throwable cause) {
    super(message, cause);
  }
}
