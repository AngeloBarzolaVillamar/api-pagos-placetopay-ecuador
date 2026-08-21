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

/** JPA entity for the {@code payment_session} table. */
@Entity
@Table(name = "payment_session")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PaymentSessionEntity {

  @Id private UUID id;

  @Column(name = "request_id", unique = true)
  private Long requestId;

  @Column(name = "merchant_reference", nullable = false, unique = true, length = 64)
  private String merchantReference;

  @Column(name = "session_type", nullable = false, length = 20)
  private String sessionType;

  @Column(name = "process_url")
  private String processUrl;

  @Column(nullable = false, length = 20)
  private String status;

  @Column(name = "status_reason", length = 10)
  private String statusReason;

  @Column(name = "status_message", length = 255)
  private String statusMessage;

  @Column(name = "status_date")
  private OffsetDateTime statusDate;

  @Column(columnDefinition = "TEXT")
  private String description;

  @Column(name = "currency", nullable = false, length = 3)
  private String currency;

  @Column(name = "amount_total", nullable = false, precision = 14, scale = 2)
  private BigDecimal amountTotal;

  @Column(name = "allow_partial", nullable = false)
  private boolean allowPartial;

  @Column(nullable = false)
  private boolean subscribe;

  @Column(name = "return_url", nullable = false, columnDefinition = "TEXT")
  private String returnUrl;

  @Column(name = "cancel_url", columnDefinition = "TEXT")
  private String cancelUrl;

  @Column(name = "ip_address", nullable = false, length = 46)
  private String ipAddress;

  @Column(name = "user_agent", nullable = false, length = 255)
  private String userAgent;

  @Column(length = 5)
  private String locale;

  @Column(name = "payment_method", length = 100)
  private String paymentMethod;

  @Column(name = "skip_result", nullable = false)
  private boolean skipResult;

  @Column(name = "no_buyer_fill", nullable = false)
  private boolean noBuyerFill;

  @Column(name = "expiration_at", nullable = false)
  private OffsetDateTime expirationAt;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(name = "buyer_data", columnDefinition = "jsonb")
  private String buyerData;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(name = "payer_data", columnDefinition = "jsonb")
  private String payerData;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(name = "recurring_data", columnDefinition = "jsonb")
  private String recurringData;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(name = "dispersion_data", columnDefinition = "jsonb")
  private String dispersionData;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(name = "subscription_data", columnDefinition = "jsonb")
  private String subscriptionData;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(name = "raw_request", nullable = false, columnDefinition = "jsonb")
  private String rawRequest;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(name = "raw_response", columnDefinition = "jsonb")
  private String rawResponse;

  @Column(name = "created_at", nullable = false)
  private OffsetDateTime createdAt;

  @Column(name = "updated_at", nullable = false)
  private OffsetDateTime updatedAt;
}
