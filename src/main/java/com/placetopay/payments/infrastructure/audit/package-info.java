/**
 * Audit infrastructure — HTTP interceptor for logging outbound PlacetoPay API calls.
 *
 * <p>Contains the {@link com.placetopay.payments.infrastructure.audit.AuditInterceptor} which
 * captures every PlacetoPay API call and persists it to the {@code api_audit_log} table via
 * {@link com.placetopay.payments.domain.repository.ApiAuditLogPort}.
 */
package com.placetopay.payments.infrastructure.audit;
