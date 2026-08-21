package com.placetopay.payments.infrastructure.audit;

import com.placetopay.payments.domain.repository.ApiAuditLogPort;
import com.placetopay.payments.domain.repository.ApiAuditLogPort.ApiAuditLogEntry;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.util.UUID;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpRequest;
import org.springframework.http.client.ClientHttpRequestExecution;
import org.springframework.http.client.ClientHttpRequestInterceptor;
import org.springframework.http.client.ClientHttpResponse;
import org.springframework.stereotype.Component;

/**
 * HTTP interceptor that audits every outbound PlacetoPay API call.
 *
 * <p>Captures the endpoint, HTTP method, sanitized request body, response body, HTTP status,
 * duration, and a correlation ID. The audit entry is persisted via {@link ApiAuditLogPort}.
 *
 * <p>Sensitive fields ({@code tranKey}) in the request body are redacted before persistence
 * to comply with security requirements (R7 — no sensitive data in logs).
 *
 * <p>If audit persistence fails, the error is logged but the API call is not affected —
 * audit logging must never break the business operation.
 */
@Component
public class AuditInterceptor implements ClientHttpRequestInterceptor {

  private static final Logger log = LoggerFactory.getLogger(AuditInterceptor.class);

  /**
   * Regex pattern to redact {@code tranKey} values in JSON request bodies.
   *
   * <p>Matches {@code "tranKey":"any-value"} and replaces the value with {@code [REDACTED]}.
   */
  private static final Pattern TRAN_KEY_PATTERN =
      Pattern.compile("\"tranKey\"\\s*:\\s*\"[^\"]*\"");

  /**
   * Regex pattern to redact subscription {@code token} values in JSON request bodies.
   *
   * <p>Matches {@code "token":"any-value"} (string values only, not {@code "token":{...} objects})
   * and replaces the value with {@code [REDACTED]}. This prevents subscription tokens from
   * being persisted in the audit log (R7 — no sensitive data in logs).
   */
  private static final Pattern TOKEN_VALUE_PATTERN =
      Pattern.compile("\"token\"\\s*:\\s*\"[^\"]*\"");

  private final ApiAuditLogPort auditLogPort;

  public AuditInterceptor(ApiAuditLogPort auditLogPort) {
    this.auditLogPort = auditLogPort;
  }

  @Override
  public ClientHttpResponse intercept(
      HttpRequest request, byte[] body, ClientHttpRequestExecution execution) throws IOException {

    String correlationId = UUID.randomUUID().toString();
    long startTime = System.currentTimeMillis();

    ClientHttpResponse response;
    int httpStatus = 0;
    String responseBodyStr = null;

    try {
      response = execution.execute(request, body);
      BufferedClientHttpResponse bufferedResponse = new BufferedClientHttpResponse(response);
      httpStatus = bufferedResponse.getStatusCode().value();
      responseBodyStr = bufferedResponse.bodyAsString();
      response = bufferedResponse;
    } catch (IOException e) {
      // API call failed — still record the audit entry with no response
      persistAuditEntry(
          request,
          body,
          null,
          null,
          correlationId,
          startTime);
      throw e;
    } catch (RuntimeException e) {
      // Non-IO failures (e.g. ResourceAccessException) also need audit trail
      persistAuditEntry(
          request,
          body,
          null,
          null,
          correlationId,
          startTime);
      throw e;
    }

    persistAuditEntry(
        request,
        body,
        responseBodyStr,
        httpStatus,
        correlationId,
        startTime);

    return response;
  }

  /**
   * Persists an audit log entry. Failures are logged but never propagated.
   *
   * @param request the HTTP request
   * @param requestBody raw request body bytes
   * @param responseBody sanitized response body string, or {@code null}
   * @param httpStatus HTTP status code, or {@code null} if the call failed
   * @param correlationId correlation identifier
   * @param startTime start time in millis for duration calculation
   */
  private void persistAuditEntry(
      HttpRequest request,
      byte[] requestBody,
      String responseBody,
      Integer httpStatus,
      String correlationId,
      long startTime) {

    try {
      int durationMs = (int) (System.currentTimeMillis() - startTime);
      String endpoint = request.getURI().getPath();
      String method = request.getMethod().name();
      String sanitizedRequestBody = sanitizeRequestBody(requestBody);

      ApiAuditLogEntry entry =
          new ApiAuditLogEntry(
              UUID.randomUUID(),
              endpoint,
              method,
              sanitizedRequestBody,
              responseBody != null && !responseBody.isBlank()
                  ? ensureJson(responseBody)
                  : null,
              httpStatus,
              durationMs,
              correlationId,
              OffsetDateTime.now());

      auditLogPort.save(entry);
    } catch (Exception e) {
      log.error(
          "Failed to persist API audit log entry for {} {}: {}",
          request.getMethod(),
          request.getURI().getPath(),
          e.getMessage(),
          e);
    }
  }

  /**
   * Sanitizes the request body by redacting sensitive fields and ensuring valid JSON.
   *
   * <p>Replaces {@code tranKey} and subscription {@code token} values with {@code [REDACTED]}
   * to comply with R7 (no sensitive data in logs).
   *
   * <p>If the body is not valid JSON (e.g. plain text error messages), it is wrapped as a
   * JSON string value to satisfy the JSONB column constraint in PostgreSQL.
   *
   * @param requestBody raw request body bytes
   * @return sanitized JSON string, or {@code null} if the body is empty
   */
  private String sanitizeRequestBody(byte[] requestBody) {
    if (requestBody == null || requestBody.length == 0) {
      return null;
    }
    String json = new String(requestBody, StandardCharsets.UTF_8);
    json = TRAN_KEY_PATTERN.matcher(json).replaceAll("\"tranKey\":\"[REDACTED]\"");
    json = TOKEN_VALUE_PATTERN.matcher(json).replaceAll("\"token\":\"[REDACTED]\"");
    return ensureJson(json);
  }

  /**
   * Ensures a string is valid JSON for persistence in a JSONB column.
   *
   * <p>If the string is valid JSON (object, array, or primitive), it is returned as-is.
   * Otherwise, it is wrapped as a JSON string value (e.g. {@code "plain text"} becomes
   * {@code "\"plain text\""}).
   *
   * @param value the string to validate
   * @return a valid JSON string
   */
  private String ensureJson(String value) {
    if (value == null || value.isBlank()) {
      return null;
    }
    String trimmed = value.trim();
    if (trimmed.startsWith("{") || trimmed.startsWith("[")) {
      return value;
    }
    return "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
  }
}
