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

/** JPA entity for the {@code transaction_action} table. */
@Entity
@Table(name = "transaction_action")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TransactionActionEntity {

  @Id private UUID id;

  @Column(name = "payment_transaction_id", nullable = false)
  private UUID paymentTransactionId;

  @Column(name = "internal_reference", nullable = false)
  private Long internalReference;

  @Column(nullable = false, length = 20)
  private String action;

  @Column(name = "amount_currency", length = 3)
  private String amountCurrency;

  @Column(name = "amount_total", precision = 14, scale = 2)
  private BigDecimal amountTotal;

  @Column(nullable = false, length = 20)
  private String status;

  @Column(name = "status_reason", length = 10)
  private String statusReason;

  @Column(name = "status_message", length = 255)
  private String statusMessage;

  @Column(name = "status_date")
  private OffsetDateTime statusDate;

  @Column(name = "\"authorization\"", length = 30)
  private String authorization;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(name = "raw_request", nullable = false, columnDefinition = "jsonb")
  private String rawRequest;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(name = "raw_response", nullable = false, columnDefinition = "jsonb")
  private String rawResponse;

  @Column(name = "created_at", nullable = false)
  private OffsetDateTime createdAt;
}
