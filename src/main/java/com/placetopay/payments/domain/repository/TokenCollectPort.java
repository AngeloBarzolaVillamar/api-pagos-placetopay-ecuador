package com.placetopay.payments.domain.repository;

import com.placetopay.payments.domain.model.TokenCollect;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Domain port for token collect persistence.
 *
 * <p>Defined in the domain layer so use cases depend on this abstraction,
 * not on the concrete JPA repository in infrastructure.
 */
public interface TokenCollectPort {

  /**
   * Persists a token collect (insert or update).
   *
   * @param tokenCollect the token collect to persist
   * @return the persisted token collect with any generated values
   */
  TokenCollect save(TokenCollect tokenCollect);

  /**
   * Finds a token collect by its unique identifier.
   *
   * @param id the token collect identifier
   * @return the token collect if found, empty otherwise
   */
  Optional<TokenCollect> findById(UUID id);

  /**
   * Finds all token collects associated with a payment subscription.
   *
   * @param paymentSubscriptionId the payment subscription identifier
   * @return list of token collects for the subscription, empty if none found
   */
  List<TokenCollect> findByPaymentSubscriptionId(UUID paymentSubscriptionId);

  /**
   * Finds token collects by merchant reference.
   *
   * @param reference the merchant reference
   * @return list of token collects with that reference
   */
  List<TokenCollect> findByReference(String reference);
}
