package com.placetopay.payments.domain.repository;

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * Domain port for API audit log persistence.
 *
 * <p>Provides an audit trail for every outbound HTTP call made to the PlacetoPay API,
 * capturing the endpoint, method, sanitized request/response bodies, HTTP status,
 * response duration, and a correlation identifier.
 */
public interface ApiAuditLogPort {

  /**
   * Audit log entry record capturing all relevant data from an outbound API call.
   *
   * @param id unique identifier for the audit entry
   * @param apiEndpoint the API endpoint path called (e.g. {@code /api/session})
   * @param httpMethod the HTTP method used (e.g. {@code POST})
   * @param requestBody sanitized JSON request body, or {@code null} if no body
   * @param responseBody JSON response body, or {@code null} if no body
   * @param httpStatus HTTP status code of the response, or {@code null} if the call failed
   * @param durationMs response time in milliseconds
   * @param correlationId correlation identifier for tracing
   * @param createdAt date-time when the API call was made
   */
  record ApiAuditLogEntry(
      UUID id,
      String apiEndpoint,
      String httpMethod,
      String requestBody,
      String responseBody,
      Integer httpStatus,
      Integer durationMs,
      String correlationId,
      OffsetDateTime createdAt) {}

  /**
   * Persists an audit log entry.
   *
   * @param entry the audit entry to persist
   */
  void save(ApiAuditLogEntry entry);
}
