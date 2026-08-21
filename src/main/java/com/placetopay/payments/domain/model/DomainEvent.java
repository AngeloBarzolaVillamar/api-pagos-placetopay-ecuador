package com.placetopay.payments.domain.model;

import java.time.OffsetDateTime;
import java.util.Objects;
import java.util.UUID;

/**
 * Base record for all domain events published via {@code EventPublisherPort}.
 *
 * <p>Each event captures a meaningful business occurrence (payment approved,
 * subscription created, autopay registered, etc.) with enough context for
 * downstream consumers to react without querying the aggregate root.
 *
 * <p>Events are immutable and identified by a unique {@code eventId}. The
 * {@code aggregateId} references the domain entity that produced the event
 * (e.g. a PaymentSession UUID). The {@code payload} contains event-specific
 * data serialized as JSON.
 *
 * @param eventId       unique identifier for this event occurrence
 * @param eventType     human-readable event type (e.g. "PaymentApproved")
 * @param aggregateId   identifier of the aggregate that produced the event
 * @param aggregateType type of the aggregate (e.g. "PaymentSession")
 * @param timestamp     when the event occurred
 * @param payload       event-specific data as JSON string
 */
public record DomainEvent(
    UUID eventId,
    String eventType,
    UUID aggregateId,
    String aggregateType,
    OffsetDateTime timestamp,
    String payload) {

  /**
   * Compact constructor with validation.
   *
   * @throws NullPointerException if any required field is null
   * @throws IllegalArgumentException if eventType or aggregateType is blank
   */
  public DomainEvent {
    Objects.requireNonNull(eventId, "eventId must not be null");
    Objects.requireNonNull(eventType, "eventType must not be null");
    if (eventType.isBlank()) {
      throw new IllegalArgumentException("eventType must not be blank");
    }
    Objects.requireNonNull(aggregateId, "aggregateId must not be null");
    Objects.requireNonNull(aggregateType, "aggregateType must not be null");
    if (aggregateType.isBlank()) {
      throw new IllegalArgumentException("aggregateType must not be blank");
    }
    Objects.requireNonNull(timestamp, "timestamp must not be null");
    payload = payload != null ? payload : "{}";
  }

  /**
   * Factory method to create a new domain event with a generated UUID and current timestamp.
   *
   * @param eventType     human-readable event type
   * @param aggregateId   identifier of the producing aggregate
   * @param aggregateType type of the producing aggregate
   * @param payload       event-specific data as JSON string
   * @return a new DomainEvent
   */
  public static DomainEvent create(
      String eventType, UUID aggregateId, String aggregateType, String payload) {
    return new DomainEvent(
        UUID.randomUUID(),
        eventType,
        aggregateId,
        aggregateType,
        OffsetDateTime.now(),
        payload);
  }
}
