package com.placetopay.payments.domain.repository;

import com.placetopay.payments.domain.model.PaymentSession;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Domain port for payment session persistence.
 *
 * <p>Defined in the domain layer so use cases depend on this abstraction,
 * not on the concrete JPA repository in infrastructure.
 */
public interface PaymentSessionPort {

  /**
   * Persists a payment session (insert or update).
   *
   * @param session the session to persist
   * @return the persisted session with any generated values
   */
  PaymentSession save(PaymentSession session);

  /**
   * Updates the raw request and response audit data for a persisted session.
   *
   * <p>Called after {@link #save} to store the exact JSON sent to and received
   * from PlacetoPay, enabling full audit traceability.
   *
   * @param id the session UUID
   * @param rawRequest raw JSON request sent to PlacetoPay
   * @param rawResponse raw JSON response received from PlacetoPay
   */
  void updateRawData(UUID id, String rawRequest, String rawResponse);

  /**
   * Finds a session by its merchant reference.
   *
   * @param merchantReference the business reference
   * @return the session if found, empty otherwise
   */
  Optional<PaymentSession> findByMerchantReference(String merchantReference);

  /**
   * Finds a session by its PlacetoPay request identifier.
   *
   * @param requestId the PlacetoPay session identifier
   * @return the session if found, empty otherwise
   */
  Optional<PaymentSession> findByRequestId(Long requestId);

  /**
   * Finds all sessions with PENDING status whose expiration date-time is before the given
   * threshold.
   *
   * <p>Used by the reconciliation job to identify sessions that should have been completed
   * but are still pending locally.
   *
   * @param expirationThreshold the cut-off date-time (typically now)
   * @return list of expired PENDING sessions, empty if none found
   */
  List<PaymentSession> findExpiredPendingSessions(OffsetDateTime expirationThreshold);
}
