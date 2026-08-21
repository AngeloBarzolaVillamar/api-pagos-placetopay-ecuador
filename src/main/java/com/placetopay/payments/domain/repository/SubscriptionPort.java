package com.placetopay.payments.domain.repository;

import com.placetopay.payments.domain.model.Subscription;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Domain port for subscription persistence.
 *
 * <p>Defined in the domain layer so use cases depend on this abstraction,
 * not on the concrete JPA repository in infrastructure.
 */
public interface SubscriptionPort {

  /**
   * Persists a subscription (insert or update).
   *
   * @param subscription the subscription to persist
   * @return the persisted subscription with any generated values
   */
  Subscription save(Subscription subscription);

  /**
   * Finds a subscription by its unique identifier.
   *
   * @param id the subscription identifier
   * @return the subscription if found, empty otherwise
   */
  Optional<Subscription> findById(UUID id);

  /**
   * Finds all subscriptions associated with a payment session.
   *
   * @param paymentSessionId the payment session identifier
   * @return list of subscriptions for the session, empty if none found
   */
  List<Subscription> findByPaymentSessionId(UUID paymentSessionId);

  /**
   * Finds a subscription by its token.
   *
   * @param token the full token string
   * @return the subscription if found, empty otherwise
   */
  Optional<Subscription> findByToken(String token);
}
