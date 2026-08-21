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

/**
 * JPA entity for the {@code api_audit_log} table.
 *
 * <p>Stores an audit record for every outbound HTTP call made to the PlacetoPay API,
 * including the endpoint, HTTP method, sanitized request/response bodies, status code,
 * duration, and a correlation identifier.
 */
@Entity
@Table(name = "api_audit_log")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ApiAuditLogEntity {

  @Id private UUID id;

  @Column(name = "api_endpoint", length = 100, nullable = false)
  private String apiEndpoint;

  @Column(name = "http_method", length = 10, nullable = false)
  private String httpMethod;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(columnDefinition = "jsonb")
  private String requestBody;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(columnDefinition = "jsonb")
  private String responseBody;

  @Column(name = "http_status")
  private Integer httpStatus;

  @Column(name = "duration_ms")
  private Integer durationMs;

  @Column(name = "correlation_id", length = 50)
  private String correlationId;

  @Column(name = "created_at", nullable = false)
  private OffsetDateTime createdAt;
}
