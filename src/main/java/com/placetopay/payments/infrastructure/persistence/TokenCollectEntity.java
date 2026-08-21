package com.placetopay.payments.infrastructure.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** JPA entity for the {@code token_collect} table. */
@Entity
@Table(name = "token_collect")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TokenCollectEntity {

  @Id private UUID id;

  @Column(name = "payment_subscription_id")
  private UUID paymentSubscriptionId;

  @Column(nullable = false, length = 64)
  private String reference;

  @Column(columnDefinition = "text")
  private String description;

  @Column(nullable = false, length = 3)
  private String currency;

  @Column(name = "amount_total", nullable = false, precision = 14, scale = 2)
  private BigDecimal amountTotal;

  @Column(nullable = false, length = 20)
  private String status;

  @Column(name = "status_reason", length = 10)
  private String statusReason;

  @Column(name = "status_message", length = 255)
  private String statusMessage;

  @Column(name = "status_date")
  private OffsetDateTime statusDate;

  @Column(name = "internal_reference")
  private Long internalReference;

  @Column(name = "\"authorization\"", length = 30)
  private String authorization;

  @Column(length = 30)
  private String receipt;

  @Column(length = 20)
  private String franchise;

  @Column(name = "payment_method", length = 20)
  private String paymentMethod;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(name = "payer_data", columnDefinition = "jsonb")
  private String payerData;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(name = "raw_request", nullable = false, columnDefinition = "jsonb")
  private String rawRequest;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(name = "raw_response", nullable = false, columnDefinition = "jsonb")
  private String rawResponse;

  @Column(name = "created_at", nullable = false)
  private OffsetDateTime createdAt;
}
