package com.placetopay.payments.infrastructure.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** JPA entity for the {@code payment_autopay} table. */
@Entity
@Table(name = "payment_autopay")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PaymentAutopayEntity {

  @Id private UUID id;

  @Column(name = "payment_session_id", nullable = false)
  private UUID paymentSessionId;

  @Column(name = "autopay_id", length = 255)
  private String autopayId;

  @Column(name = "site_id", length = 50)
  private String siteId;

  @Column(nullable = false, length = 20)
  private String status;

  @Column(name = "status_reason", length = 10)
  private String statusReason;

  @Column(name = "status_message", length = 255)
  private String statusMessage;

  @Column(name = "status_date")
  private OffsetDateTime statusDate;

  @Column(length = 64)
  private String reference;

  @Column(columnDefinition = "text")
  private String description;

  @Column(length = 10)
  private String action;

  @Column(name = "due_day")
  private Integer dueDay;

  @Column(name = "recurring_type", length = 20)
  private String recurringType;

  @Column(length = 5)
  private String periodicity;

  @Column(name = "\"interval\"")
  private Integer interval;

  @Column(name = "max_periods")
  private Integer maxPeriods;

  @Column(name = "start_date")
  private LocalDate startDate;

  @Column(name = "next_payment")
  private LocalDate nextPayment;

  @Column(name = "due_date")
  private LocalDate dueDate;

  @Column(name = "notification_url", columnDefinition = "text")
  private String notificationUrl;

  @Column(length = 3)
  private String currency;

  @Column(name = "amount_total", precision = 14, scale = 2)
  private BigDecimal amountTotal;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(name = "payer_data", columnDefinition = "jsonb")
  private String payerData;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(name = "instrument_data", columnDefinition = "jsonb")
  private String instrumentData;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(name = "additional_data", columnDefinition = "jsonb")
  private String additionalData;

  @Column(name = "accepted_at")
  private OffsetDateTime acceptedAt;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(name = "raw_response", columnDefinition = "jsonb")
  private String rawResponse;

  @Column(name = "created_at", nullable = false)
  private OffsetDateTime createdAt;
}
