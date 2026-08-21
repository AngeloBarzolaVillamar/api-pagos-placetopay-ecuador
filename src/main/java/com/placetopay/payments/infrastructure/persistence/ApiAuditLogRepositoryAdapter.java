package com.placetopay.payments.infrastructure.persistence;

import com.placetopay.payments.domain.repository.ApiAuditLogPort;
import org.springframework.stereotype.Component;

/**
 * Adapter implementing {@link ApiAuditLogPort} using JPA repository.
 *
 * <p>Bridges the domain port with the infrastructure JPA entity for API audit log persistence.
 */
@Component
public class ApiAuditLogRepositoryAdapter implements ApiAuditLogPort {

  private final ApiAuditLogRepository repository;

  public ApiAuditLogRepositoryAdapter(ApiAuditLogRepository repository) {
    this.repository = repository;
  }

  @Override
  public void save(ApiAuditLogEntry entry) {
    ApiAuditLogEntity entity =
        ApiAuditLogEntity.builder()
            .id(entry.id())
            .apiEndpoint(entry.apiEndpoint())
            .httpMethod(entry.httpMethod())
            .requestBody(entry.requestBody())
            .responseBody(entry.responseBody())
            .httpStatus(entry.httpStatus())
            .durationMs(entry.durationMs())
            .correlationId(entry.correlationId())
            .createdAt(entry.createdAt())
            .build();
    repository.save(entity);
  }
}
