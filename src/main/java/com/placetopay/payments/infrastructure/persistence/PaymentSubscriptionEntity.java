package com.placetopay.payments.infrastructure.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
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

/** JPA entity for the {@code payment_subscription} table. */
@Entity
@Table(name = "payment_subscription")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PaymentSubscriptionEntity {

  @Id private UUID id;

  @Column(name = "payment_session_id", nullable = false)
  private UUID paymentSessionId;

  @Column(nullable = false, length = 20)
  private String status;

  @Column(name = "status_reason", length = 10)
  private String statusReason;

  @Column(name = "status_message", length = 255)
  private String statusMessage;

  @Column(name = "status_date")
  private OffsetDateTime statusDate;

  @Column(nullable = false, length = 20)
  private String type;

  @Column(length = 255)
  private String token;

  @Column(length = 50)
  private String subtoken;

  @Column(length = 20)
  private String franchise;

  @Column(name = "franchise_name", length = 50)
  private String franchiseName;

  @Column(name = "issuer_name", length = 100)
  private String issuerName;

  @Column(name = "last_digits", length = 4)
  private String lastDigits;

  @Column(name = "valid_until")
  private LocalDate validUntil;

  private Integer installments;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(name = "instrument_data", columnDefinition = "jsonb")
  private String instrumentData;

  @Column(name = "created_at", nullable = false)
  private OffsetDateTime createdAt;
}
