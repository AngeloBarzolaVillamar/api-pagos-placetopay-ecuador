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

/** JPA entity for the {@code payment_transaction} table. */
@Entity
@Table(name = "payment_transaction")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PaymentTransactionEntity {

  @Id private UUID id;

  @Column(name = "payment_session_id", nullable = false)
  private UUID paymentSessionId;

  @Column(name = "internal_reference")
  private Long internalReference;

  @Column(length = 64)
  private String reference;

  @Column(nullable = false, length = 20)
  private String status;

  @Column(name = "status_reason", length = 10)
  private String statusReason;

  @Column(name = "status_message", length = 255)
  private String statusMessage;

  @Column(name = "status_date")
  private OffsetDateTime statusDate;

  @Column(name = "payment_method", length = 20)
  private String paymentMethod;

  @Column(name = "payment_method_name", length = 50)
  private String paymentMethodName;

  @Column(name = "issuer_name", length = 100)
  private String issuerName;

  @Column(length = 20)
  private String franchise;

  @Column(name = "authorization_code", length = 30)
  private String authorizationCode;

  @Column(length = 30)
  private String receipt;

  @Column(nullable = false)
  private boolean refunded;

  @Column(name = "amount_from_currency", length = 3)
  private String amountFromCurrency;

  @Column(name = "amount_from_total", precision = 14, scale = 2)
  private BigDecimal amountFromTotal;

  @Column(name = "amount_to_currency", length = 3)
  private String amountToCurrency;

  @Column(name = "amount_to_total", precision = 14, scale = 2)
  private BigDecimal amountToTotal;

  @Column(name = "amount_factor", precision = 10, scale = 4)
  private BigDecimal amountFactor;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(name = "raw_response", nullable = false, columnDefinition = "jsonb")
  private String rawResponse;

  @Column(name = "created_at", nullable = false)
  private OffsetDateTime createdAt;
}
