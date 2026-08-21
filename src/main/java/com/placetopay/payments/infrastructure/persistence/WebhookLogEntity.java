package com.placetopay.payments.infrastructure.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;
import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** JPA entity for the {@code webhook_log} table. */
@Entity
@Table(name = "webhook_log")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class WebhookLogEntity {

  @Id private UUID id;

  @Column(name = "request_id")
  private Long requestId;

  @Column(length = 64)
  private String reference;

  @Column(length = 20)
  private String status;

  @Column(name = "status_reason", length = 10)
  private String statusReason;

  @Column(name = "status_message", length = 255)
  private String statusMessage;

  @Column(name = "status_date")
  private OffsetDateTime statusDate;

  @Column(length = 255)
  private String signature;

  @Column(name = "signature_valid", nullable = false)
  private boolean signatureValid;

  @Column(name = "signature_algorithm", length = 10)
  private String signatureAlgorithm;

  @Column(nullable = false)
  private boolean processed;

  @Column(name = "processed_at")
  private OffsetDateTime processedAt;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(nullable = false, columnDefinition = "jsonb")
  private String payload;

  @Column(name = "received_at", nullable = false)
  private OffsetDateTime receivedAt;
}
